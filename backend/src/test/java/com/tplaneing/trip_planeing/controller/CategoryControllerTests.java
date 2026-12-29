package com.tplaneing.trip_planeing.controller;

import com.tplaneing.trip_planeing.model.Category;
import com.tplaneing.trip_planeing.repository.CategoryRepository;
import com.tplaneing.trip_planeing.security.CustomUserDetailsService;
import com.tplaneing.trip_planeing.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static com.tplaneing.trip_planeing.TestConstants.PASSWORD;
import static com.tplaneing.trip_planeing.TestConstants.USERNAME;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Slice test for {@link CategoryController}. Same shape as {@link NotebookControllerTests}: the
 * repository is mocked so this needs no Postgres, and {@code SecurityConfig} is imported because
 * {@code @WebMvcTest} does not component-scan {@code @Configuration} classes.
 */
@WebMvcTest(CategoryController.class)
@Import(SecurityConfig.class)
class CategoryControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryRepository categoryRepository;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    /**
     * The category wire contract. {@code NotesApplet.jsx} does
     * {@code savedCategories.map(cat => cat.content)} to build the dropdown and overwrites its
     * hardcoded fallback array unconditionally, so renaming {@code Category.content} empties the
     * category selector with no error anywhere.
     */
    @Test
    void testGetCategory_returnsContentFieldInJson() throws Exception {
        given(customUserDetailsService.loadUserByUsername(USERNAME))
                .willReturn(User.withUsername(USERNAME)
                        .password("{noop}" + PASSWORD)
                        .roles("USER")
                        .build());

        Category category = new Category();
        category.setID(1L);
        category.setContent("Activities");
        given(categoryRepository.findAll()).willReturn(List.of(category));

        mockMvc.perform(get("/category").with(httpBasic(USERNAME, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("Activities"));
    }
}
