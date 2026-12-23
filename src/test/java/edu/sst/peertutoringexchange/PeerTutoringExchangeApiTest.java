package edu.sst.peertutoringexchange;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Each test runs in a transaction that is rolled back, so tests do not see each other's records. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:api-test")
@AutoConfigureMockMvc
@Transactional
class PeerTutoringExchangeApiTest {

    private static final String ASHA = """
            {"name":"Asha Rao","email":"asha@example.test","bio":"Teaches Java to beginners","tags":["java"]}""";

    @Autowired
    private MockMvc mvc;

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private long createAsha() throws Exception {
        return idOf(send(post("/api/profiles"), ASHA).andExpect(status().isCreated()));
    }

    private String offer(long ownerId) {
        return """
                {"title":"Java collections practice","description":"Beginner exercises on lists and maps",
                 "tags":["collections"],"ownerId":%d}""".formatted(ownerId);
    }

    private long createOffer(long ownerId) throws Exception {
        return idOf(send(post("/api/listings"), offer(ownerId)).andExpect(status().isCreated()));
    }

    @Test
    void sampleWalkthrough() throws Exception {
        long tutor = createAsha();
        long listing = createOffer(tutor);

        mvc.perform(get("/api/profiles/search").param("tag", "JaVa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Asha Rao"));
        mvc.perform(get("/api/listings/search").param("tag", "COLLECTIONS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(listing));
        mvc.perform(get("/api/listings/by-owner/{id}", tutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Java collections practice"))
                .andExpect(jsonPath("$[0].ownerId").value(tutor))
                .andExpect(jsonPath("$[0].owner").doesNotExist());
    }

    @Test
    void emptyListsAndSearchesReturnEmptyArrays() throws Exception {
        for (String path : new String[] {"/api/profiles", "/api/listings",
                "/api/profiles/search?tag=none", "/api/listings/search?tag=none"}) {
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        }
        long tutor = createAsha();
        mvc.perform(get("/api/listings/by-owner/{id}", tutor))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void searchMatchesOnlyTheCompleteTagAndReturnsEachRecordOnce() throws Exception {
        send(post("/api/profiles"), """
                {"name":"Ben","email":"ben@example.test","bio":"Web","tags":["JavaScript","javascript"," HTML "]}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tags", contains("html", "javascript")));

        mvc.perform(get("/api/profiles/search").param("tag", "java")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/profiles/search").param("tag", "javascript")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void replaceChangesEveryFieldAndKeepsTheId() throws Exception {
        long tutor = createAsha();
        long listing = createOffer(tutor);

        send(put("/api/profiles/{id}", tutor), """
                {"id":999,"name":"Asha R","email":"asha.r@example.test","bio":"Teaches Spring","tags":["spring"]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(tutor))
                .andExpect(jsonPath("$.email").value("asha.r@example.test"))
                .andExpect(jsonPath("$.tags", contains("spring")));
        send(put("/api/listings/{id}", listing), """
                {"title":"Streams","description":"Intermediate","tags":["streams"],"ownerId":%d}""".formatted(tutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listing))
                .andExpect(jsonPath("$.title").value("Streams"))
                .andExpect(jsonPath("$.tags", contains("streams")));
        send(put("/api/profiles/{id}", tutor), "{\"name\":\"Only a name\"}").andExpect(status().isBadRequest());
    }

    @Test
    void patchChangesOnlySuppliedFieldsAndIgnoresNull() throws Exception {
        long tutor = createAsha();
        long listing = createOffer(tutor);

        send(patch("/api/profiles/{id}", tutor), "{\"bio\":\"Teaches Java and SQL\",\"name\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Teaches Java and SQL"))
                .andExpect(jsonPath("$.name").value("Asha Rao"))
                .andExpect(jsonPath("$.email").value("asha@example.test"))
                .andExpect(jsonPath("$.tags", contains("java")));
        send(patch("/api/listings/{id}", listing), "{\"title\":\"Maps only\",\"ownerId\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Maps only"))
                .andExpect(jsonPath("$.description").value("Beginner exercises on lists and maps"))
                .andExpect(jsonPath("$.tags", contains("collections")))
                .andExpect(jsonPath("$.ownerId").value(tutor));
        send(patch("/api/profiles/{id}", tutor), "{\"name\":\"  \"}").andExpect(status().isBadRequest());
        send(patch("/api/listings/{id}", listing), "{\"tags\":[]}").andExpect(status().isBadRequest());
    }

    @Test
    void duplicateEmailIsAConflict() throws Exception {
        long tutor = createAsha();
        send(post("/api/profiles"), ASHA.replace("asha@", "ASHA@")).andExpect(status().isConflict());

        long other = idOf(send(post("/api/profiles"), ASHA.replace("asha@", "other@")));
        send(patch("/api/profiles/{id}", other), "{\"email\":\"Asha@example.test\"}").andExpect(status().isConflict());
        send(put("/api/profiles/{id}", other), ASHA).andExpect(status().isConflict());

        // Keeping your own email is not a conflict
        send(put("/api/profiles/{id}", tutor), ASHA).andExpect(status().isOk());
    }

    @Test
    void invalidInputIsABadRequest() throws Exception {
        send(post("/api/profiles"), ASHA.replace("asha@example.test", "not-an-email")).andExpect(status().isBadRequest());
        send(post("/api/profiles"), ASHA.replace("[\"java\"]", "[\" \"]")).andExpect(status().isBadRequest());
        send(post("/api/profiles"), "{broken").andExpect(status().isBadRequest());
        send(post("/api/listings"), "{\"title\":\"No owner\"}").andExpect(status().isBadRequest());
        mvc.perform(get("/api/profiles/abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/profiles/search")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/listings/search").param("tag", " ")).andExpect(status().isBadRequest());
    }

    @Test
    void missingRecordsAndOwnersAreNotFound() throws Exception {
        long listing = createOffer(createAsha());

        mvc.perform(get("/api/profiles/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/listings/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/listings/by-owner/999999")).andExpect(status().isNotFound());
        send(put("/api/profiles/999999"), ASHA).andExpect(status().isNotFound());
        send(patch("/api/listings/999999"), "{}").andExpect(status().isNotFound());
        send(post("/api/listings"), offer(999999)).andExpect(status().isNotFound());
        send(put("/api/listings/{id}", listing), offer(999999)).andExpect(status().isNotFound());
        send(patch("/api/listings/{id}", listing), "{\"ownerId\":999999}").andExpect(status().isNotFound());
    }
}
