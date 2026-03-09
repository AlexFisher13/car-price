package ru.carprice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.carprice.entity.CarListing;

import java.util.List;
import java.util.Optional;

public interface CarListingRepository extends JpaRepository<CarListing, Long> {

    @Query(value = """
            SELECT DISTINCT ON (brand_slug) brand_slug, brand_name
            FROM car_listings
            WHERE brand_name IS NOT NULL AND brand_name <> ''
            ORDER BY brand_slug, brand_name
            """, nativeQuery = true)
    List<Object[]> findDistinctBrands();

    @Query(value = """
            SELECT DISTINCT model
            FROM car_listings
            WHERE brand_slug = :slug AND model IS NOT NULL AND model <> ''
            ORDER BY model
            """, nativeQuery = true)
    List<String> findModelsByBrandSlug(@Param("slug") String slug);

    @Query(value = """
            SELECT
                (EXTRACT(YEAR FROM NOW()) - year) AS age,
                AVG(price)                         AS avg_price,
                COUNT(*)                           AS cnt
            FROM car_listings
            WHERE brand_slug = :slug
              AND model       = :model
              AND price > 0
              AND year  > 0
            GROUP BY age
            HAVING COUNT(*) >= 3
            ORDER BY age
            """, nativeQuery = true)
    List<Object[]> findDepreciationData(@Param("slug") String slug,
                                        @Param("model") String model);

    @Query(value = """
            SELECT brand_name
            FROM car_listings
            WHERE brand_slug = :slug AND brand_name IS NOT NULL
            LIMIT 1
            """, nativeQuery = true)
    Optional<String> findBrandNameBySlug(@Param("slug") String slug);
}
