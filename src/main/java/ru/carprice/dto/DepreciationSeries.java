package ru.carprice.dto;

import java.util.List;

public record DepreciationSeries(String label, List<DepreciationPoint> points) {}
