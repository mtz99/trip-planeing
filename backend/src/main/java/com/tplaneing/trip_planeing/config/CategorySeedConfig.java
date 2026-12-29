package com.tplaneing.trip_planeing.config;

import com.tplaneing.trip_planeing.model.Category;
import com.tplaneing.trip_planeing.repository.CategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.stream.Stream;

/**
 * Seeds the default note categories on startup.
 *
 * <p>This used to be a {@code @Bean} method on {@code TripPlaneingApplication} itself. That leaked
 * into every {@code @WebMvcTest}: the slice still loads the {@code @SpringBootApplication} class as
 * its configuration root, and the web-slice type filter only trims component-scanned classes — not
 * {@code @Bean} methods on the root config. So the runner was instantiated in every controller
 * slice test and demanded a {@code CategoryRepository} mock that the test had no use for. Living in
 * its own {@code @Configuration} keeps it out of the web slice entirely.
 *
 * <p>Behavior is unchanged: same bean, same lifecycle, same idempotent guard. It runs after
 * Hibernate's DDL, so the table exists by the time it queries.
 *
 * <p>This runner is load-bearing. {@code NotesApplet.jsx} seeds its category state with a hardcoded
 * array but then overwrites it from {@code GET /category} unconditionally, with no fallback — and
 * {@code apiService.js} has no {@code postCategory} function, so a user cannot create a category
 * through the UI. An empty {@code Category} table therefore leaves the dropdown permanently empty.
 */
@Configuration
public class CategorySeedConfig {

    @Bean
    CommandLineRunner seedCategories(CategoryRepository categoryRepository) {
        return args -> {
            //Check if categories already exist
            if (categoryRepository.count() == 0) {
                Stream.of("Activities", "Food", "Hotels", "Transportation")
                        .forEach(categoryContent -> {
                            Category category = new Category();
                            category.setContent(categoryContent);
                            categoryRepository.save(category);
                        });
            }
        };
    }
}
