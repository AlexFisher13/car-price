package ru.carprice.service;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import ru.carprice.dto.ImportStatusDto;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportService.class);

    private final JdbcTemplate jdbcTemplate;

    @Value("${csv.import.path}")
    private String csvPath;

    @Value("${csv.import.batch-size:1000}")
    private int batchSize;

    private final AtomicLong processedRows = new AtomicLong(0);
    private final AtomicLong insertedRows  = new AtomicLong(0);
    private volatile Status status = Status.IDLE;
    private volatile String errorMessage;

    public enum Status { IDLE, RUNNING, DONE, ERROR }

    public ImportService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Async
    public void startImport() {
        if (status == Status.RUNNING) return;

        status = Status.RUNNING;
        processedRows.set(0);
        insertedRows.set(0);
        errorMessage = null;

        log.info("Import started from: {}", csvPath);

        try {
            jdbcTemplate.execute("TRUNCATE TABLE car_listings RESTART IDENTITY");

            try (var fis    = new FileInputStream(csvPath);
                 var isr    = new InputStreamReader(fis, StandardCharsets.UTF_8);
                 var reader = new BufferedReader(isr, 8 * 1024 * 1024);
                 var parser = CSVFormat.DEFAULT.builder()
                         .setHeader()
                         .setSkipHeaderRecord(true)
                         .setIgnoreEmptyLines(true)
                         .setTrim(true)
                         .build()
                         .parse(reader)) {

                List<Object[]> batch = new ArrayList<>(batchSize);

                for (CSVRecord record : parser) {
                    processedRows.incrementAndGet();

                    Object[] row = parseRow(record);
                    if (row != null) {
                        batch.add(row);
                    }

                    if (batch.size() >= batchSize) {
                        insertBatch(batch);
                        batch.clear();
                    }

                    if (processedRows.get() % 100_000 == 0) {
                        log.info("Processed: {}, Inserted: {}", processedRows.get(), insertedRows.get());
                    }
                }

                if (!batch.isEmpty()) {
                    insertBatch(batch);
                }
            }

            status = Status.DONE;
            log.info("Import done. Processed: {}, Inserted: {}", processedRows.get(), insertedRows.get());

        } catch (Exception e) {
            status = Status.ERROR;
            errorMessage = e.getMessage();
            log.error("Import failed", e);
        }
    }

    private Object[] parseRow(CSVRecord record) {
        try {
            String name      = record.get("Название машины");
            String brandSlug = record.get("Метка");
            String yearStr   = record.get("Год");
            String priceStr  = record.get("Цена");

            if (isBlank(brandSlug) || isBlank(name)) return null;

            Short year  = parseShort(yearStr);
            Long  price = parseLong(priceStr);

            if (year == null || year <= 0 || price == null || price <= 0) return null;

            String model     = extractModel(name, brandSlug);
            String brandName = extractBrandName(name, brandSlug);
            Integer mileage  = parseInt(record.get("Пробег"));
            String engineType    = trim(record.get("Тип двигателя"));
            String transmission  = trim(record.get("Коробка передач"));
            String bodyType      = firstValue(record.get("Тип кузова"));
            String region        = trim(record.get("Регион"));

            return new Object[]{name, brandSlug, brandName, model, year, price,
                                 mileage, engineType, transmission, bodyType, region};
        } catch (Exception e) {
            return null;
        }
    }

    private void insertBatch(List<Object[]> batch) {
        jdbcTemplate.batchUpdate(
            """
            INSERT INTO car_listings
                (name, brand_slug, brand_name, model, year, price,
                 mileage, engine_type, transmission, body_type, region)
            VALUES (?,?,?,?,?,?,?,?,?,?,?)
            """,
            batch
        );
        insertedRows.addAndGet(batch.size());
    }

    // --- parsing helpers ---

    private String extractBrandName(String name, String brandSlug) {
        int wordCount = brandSlug.split("_").length;
        String[] words = name.trim().split("\\s+");
        int take = Math.min(wordCount, words.length);
        return String.join(" ", Arrays.copyOfRange(words, 0, take));
    }

    private String extractModel(String name, String brandSlug) {
        int wordCount = brandSlug.split("_").length;
        String[] words = name.trim().split("\\s+");
        if (words.length <= wordCount) return name.trim();
        return String.join(" ", Arrays.copyOfRange(words, wordCount, words.length));
    }

    private Short parseShort(String s) {
        if (isBlank(s)) return null;
        try {
            return (short) Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long parseLong(String s) {
        if (isBlank(s)) return null;
        try {
            return (long) Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseInt(String s) {
        if (isBlank(s)) return null;
        try {
            return (int) Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String firstValue(String s) {
        if (isBlank(s)) return null;
        return s.contains("//") ? s.split("//")[0].trim() : s.trim();
    }

    private String trim(String s) {
        return isBlank(s) ? null : s.trim();
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    // --- status ---

    public ImportStatusDto getStatusDto() {
        return new ImportStatusDto(
            status.name(),
            processedRows.get(),
            insertedRows.get(),
            errorMessage
        );
    }

    public boolean isRunning() {
        return status == Status.RUNNING;
    }
}
