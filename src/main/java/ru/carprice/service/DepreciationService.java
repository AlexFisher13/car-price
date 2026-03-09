package ru.carprice.service;

import org.springframework.stereotype.Service;
import ru.carprice.dto.BrandDto;
import ru.carprice.dto.DepreciationPoint;
import ru.carprice.dto.DepreciationSeries;
import ru.carprice.repository.CarListingRepository;

import java.util.Comparator;
import java.util.List;

@Service
public class DepreciationService {

    private final CarListingRepository repository;

    public DepreciationService(CarListingRepository repository) {
        this.repository = repository;
    }

    public List<BrandDto> getAllBrands() {
        return repository.findDistinctBrands().stream()
                .map(row -> new BrandDto((String) row[0], (String) row[1]))
                .sorted(Comparator.comparing(BrandDto::displayName))
                .toList();
    }

    public List<String> getModels(String brandSlug) {
        return repository.findModelsByBrandSlug(brandSlug);
    }

    public DepreciationSeries getDepreciation(String brandSlug, String model) {
        List<Object[]> rows = repository.findDepreciationData(brandSlug, model);

        List<DepreciationPoint> points = rows.stream()
                .map(row -> new DepreciationPoint(
                        ((Number) row[0]).intValue(),
                        ((Number) row[1]).longValue(),
                        ((Number) row[2]).longValue()
                ))
                .filter(p -> p.age() >= 0 && p.age() <= 50)
                .toList();

        String brandName = repository.findBrandNameBySlug(brandSlug).orElse(brandSlug);
        return new DepreciationSeries(brandName + " " + model, points);
    }
}
