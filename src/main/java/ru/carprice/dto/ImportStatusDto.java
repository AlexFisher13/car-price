package ru.carprice.dto;

public record ImportStatusDto(
        String status,
        long processedRows,
        long insertedRows,
        String errorMessage
) {}
