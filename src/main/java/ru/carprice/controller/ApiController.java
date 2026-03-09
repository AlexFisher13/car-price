package ru.carprice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.carprice.dto.BrandDto;
import ru.carprice.dto.DepreciationSeries;
import ru.carprice.dto.ImportStatusDto;
import ru.carprice.service.DepreciationService;
import ru.carprice.service.ImportService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final DepreciationService depreciationService;
    private final ImportService importService;

    public ApiController(DepreciationService depreciationService, ImportService importService) {
        this.depreciationService = depreciationService;
        this.importService = importService;
    }

    @GetMapping("/brands")
    public List<BrandDto> getBrands() {
        return depreciationService.getAllBrands();
    }

    @GetMapping("/models")
    public List<String> getModels(@RequestParam String brand) {
        return depreciationService.getModels(brand);
    }

    @GetMapping("/depreciation")
    public DepreciationSeries getDepreciation(
            @RequestParam String brand,
            @RequestParam String model) {
        return depreciationService.getDepreciation(brand, model);
    }

    @PostMapping("/import")
    public ResponseEntity<Map<String, String>> startImport() {
        if (importService.isRunning()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Импорт уже выполняется"));
        }
        importService.startImport();
        return ResponseEntity.ok(Map.of("status", "started"));
    }

    @GetMapping("/import/status")
    public ImportStatusDto getImportStatus() {
        return importService.getStatusDto();
    }
}
