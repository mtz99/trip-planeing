package com.tplaneing.trip_planeing.controller;

import com.tplaneing.trip_planeing.model.Notes;
import com.tplaneing.trip_planeing.repository.NotesRepository;
import com.tplaneing.trip_planeing.security.CustomUserDetailsService;
import com.tplaneing.trip_planeing.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static com.tplaneing.trip_planeing.TestConstants.PASSWORD;
import static com.tplaneing.trip_planeing.TestConstants.USERNAME;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Slice tests for {@link NotebookController}.
 *
 * <p>Deliberately {@code @WebMvcTest} rather than {@code @SpringBootTest}: the repository is mocked,
 * so these run with no Postgres. The existing {@code TripPlaneingApplicationTests.contextLoads} is
 * the one test that needs a live database.
 *
 * <p>{@code @Import(SecurityConfig.class)} is required. {@code @WebMvcTest} does not component-scan
 * {@code @Configuration} classes, so without the import the slice falls back to Spring Boot's
 * default security filter chain instead of the app's own rules — and the 401 test below would then
 * be asserting Spring Boot's default, not {@code SecurityConfig}. {@code SecurityConfig} takes
 * {@code CustomUserDetailsService} as a constructor argument, which is a {@code @Service} outside
 * the web slice, hence the {@code @MockitoBean} for it.
 */
@WebMvcTest(NotebookController.class)
@Import(SecurityConfig.class)
class NotebookControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotesRepository notesRepository;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    /**
     * Makes the mocked user details service answer for the one hardcoded user, so a real HTTP Basic
     * header authenticates through the actual filter chain.
     */
    private void stubTheHardcodedUser() {
        given(customUserDetailsService.loadUserByUsername(USERNAME))
                .willReturn(User.withUsername(USERNAME)
                        .password("{noop}" + PASSWORD)
                        .roles("USER")
                        .build());
    }

    /**
     * The wire contract. There is no DTO layer, so {@code Notes}' field names ARE the API contract:
     * renaming one breaks {@code frontend/src/services/apiService.js} with no compile error on
     * either side. Asserted against the serialized JSON, because JSON is what the frontend consumes.
     */
    @Test
    void testGetNotes_returnsEntityFieldNamesInJson() throws Exception {
        stubTheHardcodedUser();

        Notes note = new Notes();
        note.setID(1L);
        note.setTitle("Louvre");
        note.setContent("Book tickets for the morning slot");
        note.setCategory("Activities");
        note.setCreatedAt("6/14/2025, 9:12:03 AM");
        given(notesRepository.findAll()).willReturn(List.of(note));

        mockMvc.perform(get("/notes").with(httpBasic(USERNAME, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Louvre"))
                .andExpect(jsonPath("$[0].content").value("Book tickets for the morning slot"))
                .andExpect(jsonPath("$[0].category").value("Activities"))
                .andExpect(jsonPath("$[0].createdAt").value("6/14/2025, 9:12:03 AM"));
    }

    /**
     * The create path. {@code NotesApplet.jsx}'s {@code saveNote} puts the returned {@code savedNote}
     * straight into React state, so the response must carry the generated id — otherwise the new
     * note renders with an undefined id and the next edit or delete targets nothing.
     */
    @Test
    void testPostNotes_whenAuthenticated_returnsSavedNoteWithId() throws Exception {
        stubTheHardcodedUser();

        Notes saved = new Notes();
        saved.setID(42L);
        saved.setTitle("Hotel du Nord");
        saved.setContent("Confirmation #881204");
        saved.setCategory("Hotels");
        saved.setCreatedAt("6/14/2025, 9:12:03 AM");
        given(notesRepository.save(any(Notes.class))).willReturn(saved);

        mockMvc.perform(post("/notes")
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Hotel du Nord",
                                  "content": "Confirmation #881204",
                                  "category": "Hotels",
                                  "createdAt": "6/14/2025, 9:12:03 AM"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.title").value("Hotel du Nord"));
    }

    /**
     * Pins that {@code POST /notes} is actually protected, and doubles as a tripwire: if someone
     * edits {@code SecurityConfig} and accidentally drops the rule, this test goes red instead of
     * the hole shipping silently.
     */
    @Test
    void testPostNotes_whenUnauthenticated_returns401() throws Exception {
        mockMvc.perform(post("/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Hotel du Nord",
                                  "content": "Confirmation #881204",
                                  "category": "Hotels",
                                  "createdAt": "6/14/2025, 9:12:03 AM"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Real branch logic, not framework behavior: {@code findById(id)...orElse(notFound())}. The
     * frontend's {@code postNote} PUTs to {@code /notes/{id}} for an edit, so a 404 here is what
     * tells it the note is gone rather than silently appearing to succeed.
     */
    @Test
    void testUpdateNote_whenIdNotFound_returns404() throws Exception {
        stubTheHardcodedUser();
        given(notesRepository.findById(99L)).willReturn(Optional.empty());

        mockMvc.perform(put("/notes/99")
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Edited",
                                  "content": "Edited body",
                                  "category": "Food"
                                }
                                """))
                .andExpect(status().isNotFound());
    }
}
