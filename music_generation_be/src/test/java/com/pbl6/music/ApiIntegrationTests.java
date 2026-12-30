package com.pbl6.music;

import com.jayway.jsonpath.JsonPath;
import com.pbl6.music.client.AiMusicClient;
import com.pbl6.music.client.AiServiceException;
import com.pbl6.music.worker.GenerationJobQueue;
import com.pbl6.music.worker.GenerationWorker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.testcontainers.containers.MySQLContainer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Runs the API against a real MySQL in Docker; only the AI service is replaced. */
@SpringBootTest(properties = "app.generation.poll-delay=PT1H")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ApiIntegrationTests {

    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("PBL6").withUsername("root").withPassword("test");

    static {
        MYSQL.start();
    }

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        registry.add("DB_URL", MYSQL::getJdbcUrl);
        registry.add("DB_USERNAME", () -> "root");
        registry.add("DB_PASSWORD", MYSQL::getPassword);
        registry.add("JWT_SECRET", () -> "ab".repeat(64));
        registry.add("AI_API_KEY", () -> "test");
        registry.add("BANK_ACCOUNT", () -> "0123456789");
        registry.add("SEPAY_API_KEY", () -> "sepay-key");
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private GenerationWorker worker;
    @Autowired
    private GenerationJobQueue queue;
    @MockBean
    private AiMusicClient aiMusicClient;

    private String alice;
    private String bob;
    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void createUsers() throws Exception {
        jdbc.update("delete from generation_jobs");
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        alice = "alice" + suffix;
        bob = "bob" + suffix;
        register(alice).andExpect(status().isCreated());
        register(bob).andExpect(status().isCreated());
        aliceToken = login(alice);
        bobToken = login(bob);
        when(aiMusicClient.generateMonotone(anyString())).thenReturn("song.midi");
        when(aiMusicClient.generateMultitoneFromMidi(anyString(), any())).thenReturn("song.midi");
    }

    // --- authentication ---

    @Test
    void duplicateRegistrationIsRefusedWithoutLeakingSql() throws Exception {
        register(alice).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("EMAIL_EXISTED"));
        mvc.perform(json(post("/api/auth/register"), registration(alice, "other-" + alice + "@test.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("USER_EXISTED"))
                .andExpect(content().string(not(containsString("insert"))));
    }

    @Test
    void invalidRegistrationIsRefused() throws Exception {
        mvc.perform(json(post("/api/auth/register"), registration("someone", "not-an-email")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.email").exists());
    }

    @Test
    void failedLoginsHaveClearStatusCodes() throws Exception {
        mvc.perform(json(post("/api/auth/login"), "{\"emailRequestDTO\":\"\",\"passwordRequestDTO\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.emailRequestDTO").exists());
        mvc.perform(json(post("/api/auth/login"),
                        "{\"emailRequestDTO\":\"" + email(alice) + "\",\"passwordRequestDTO\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tamperedTokenIsRefused() throws Exception {
        mvc.perform(as(aliceToken + "x", get("/api/user/credits"))).andExpect(status().isForbidden());
    }

    // --- ownership ---

    @Test
    void usersCannotReachEachOthersData() throws Exception {
        long bobsSong = generateSong(bobToken);

        mvc.perform(as(aliceToken, get("/api/user/musics/" + bobsSong))).andExpect(status().isForbidden());
        mvc.perform(as(aliceToken, get("/api/user/musics/" + bobsSong + "/file"))).andExpect(status().isForbidden());
        mvc.perform(json(as(aliceToken, put("/api/user/musics/" + bobsSong + "/title")), "{\"title\":\"x\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(as(aliceToken, get("/api/user/" + email(bob)))).andExpect(status().isForbidden());
        mvc.perform(as(aliceToken, get("/api/user/musics/my-musics").param("composerUserName", bob)))
                .andExpect(status().isForbidden());
        mvc.perform(as(aliceToken, put("/api/admin/musics/" + bobsSong + "/purchased")))
                .andExpect(status().isForbidden());
    }

    @Test
    void usersReachTheirOwnData() throws Exception {
        long song = generateSong(aliceToken);

        mvc.perform(as(aliceToken, get("/api/user/" + email(alice))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userNameResponse").value(alice));
        mvc.perform(as(aliceToken, get("/api/user/musics/my-musics").param("composerUserName", alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].musicIdResponse").value(song));
        mvc.perform(as(aliceToken, get("/api/user/musics/my-musics").param("pageSize", "0")))
                .andExpect(status().isBadRequest());
    }

    // --- admin ---

    @Test
    void adminCreatesUserWhoCanLogIn() throws Exception {
        String carol = "carol" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(json(as(adminToken(), post("/api/admin/users/create-user")), userRequest(carol, "secret")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userRoleResponse").value("USER"));

        mvc.perform(as(login(carol), get("/api/user/credits"))).andExpect(jsonPath("$.data.balance").value(10));
    }

    @Test
    void adminMustSetPasswordOnlyWhenCreating() throws Exception {
        String admin = adminToken();
        mvc.perform(json(as(admin, post("/api/admin/users/create-user")), userRequest("nopassword", "")))
                .andExpect(status().isBadRequest());
        mvc.perform(json(as(admin, put("/api/admin/users/" + userId(bob))), userRequest(bob, "")))
                .andExpect(status().isOk());
    }

    @Test
    void updatingAUserKeepsTheRole() throws Exception {
        mvc.perform(json(as(adminToken(), put("/api/admin/users/" + userId(alice))), userRequest(alice, "")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userRoleResponse").value("ADMIN"));
    }

    @Test
    void deletingAUserRemovesTheirJobsAndCredits() throws Exception {
        generateSong(bobToken);
        String id = userId(bob);
        mvc.perform(as(adminToken(), delete("/api/admin/users/" + id))).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select count(*) from generation_jobs where user_id = uuid_to_bin(?)", Integer.class, id)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from credit_accounts where user_id = uuid_to_bin(?)", Integer.class, id)).isZero();
    }

    // --- jobs and credits ---

    @Test
    void jobRunsInTheBackgroundAndCostsOneCredit() throws Exception {
        String job = submit(aliceToken, UUID.randomUUID().toString(), 1, null).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").value("QUEUED"))
                .andReturn().getResponse().getContentAsString();
        String jobId = JsonPath.read(job, "$.data.jobId");
        assertThat(balance(aliceToken)).isEqualTo(9);

        worker.runQueue();

        mvc.perform(as(aliceToken, get("/api/user/music-jobs/" + jobId)))
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.data.musicId").isNumber());
        mvc.perform(as(bobToken, get("/api/user/music-jobs/" + jobId))).andExpect(status().isNotFound());
        verify(aiMusicClient).generateMonotone(alice);
    }

    @Test
    void midiFileIsPassedToTheAiService() throws Exception {
        byte[] midi = "MThd-rest".getBytes();
        submit(aliceToken, UUID.randomUUID().toString(), 2, midi).andExpect(status().isAccepted());
        worker.runQueue();
        verify(aiMusicClient).generateMultitoneFromMidi(eq("in.mid"), eq(midi));
    }

    @Test
    void invalidJobsCostNothing() throws Exception {
        submit(aliceToken, UUID.randomUUID().toString(), 99, null).andExpect(status().isNotFound());
        submit(aliceToken, UUID.randomUUID().toString(), 1, "hello".getBytes()).andExpect(status().isBadRequest());
        mvc.perform(as(aliceToken, multipart("/api/user/music-jobs").param("categoryId", "1")))
                .andExpect(status().isBadRequest());
        assertThat(balance(aliceToken)).isEqualTo(10);
    }

    @Test
    void simultaneousClicksWithTheSameKeyCreateAndChargeOneJob() throws Exception {
        String key = UUID.randomUUID().toString();
        List<String> responses = submitTogether(8, () -> key);

        Set<String> jobIds = new HashSet<>();
        for (String response : responses) {
            jobIds.add(JsonPath.read(response, "$.data.jobId"));
        }
        assertThat(jobIds).hasSize(1);
        assertThat(balance(aliceToken)).isEqualTo(9);
    }

    @Test
    void balanceNeverGoesBelowZero() throws Exception {
        jdbc.update("update credit_accounts set balance = 3 where user_id = uuid_to_bin(?)", userId(alice));
        List<String> responses = submitTogether(8, () -> UUID.randomUUID().toString());

        assertThat(responses).filteredOn(response -> response.contains("jobId")).hasSize(3);
        assertThat(responses).filteredOn(response -> response.contains("INSUFFICIENT_CREDIT")).hasSize(5);
        assertThat(balance(aliceToken)).isZero();
    }

    @Test
    void failedJobIsRefundedOnce() throws Exception {
        when(aiMusicClient.generateMonotone(anyString()))
                .thenThrow(new AiServiceException("Service down", false, null));
        String response = submit(aliceToken, UUID.randomUUID().toString(), 1, null).andReturn().getResponse().getContentAsString();
        UUID jobId = UUID.fromString(JsonPath.read(response, "$.data.jobId"));

        worker.runQueue();
        queue.fail(jobId, "again");
        queue.succeed(jobId, "late.midi");

        mvc.perform(as(aliceToken, get("/api/user/music-jobs/" + jobId)))
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.errorMessage").value("Service down"));
        assertThat(balance(aliceToken)).isEqualTo(10);
        mvc.perform(as(aliceToken, get("/api/user/musics/my-musics")))
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    void jobAbandonedByAStoppedBackendIsRefunded() throws Exception {
        submit(aliceToken, UUID.randomUUID().toString(), 1, null);
        queue.takeNext();
        jdbc.update("update generation_jobs set started_at = ?", LocalDateTime.now().minusHours(1));

        worker.runQueue();

        assertThat(jdbc.queryForObject("select status from generation_jobs", String.class)).isEqualTo("FAILED");
        assertThat(balance(aliceToken)).isEqualTo(10);
    }

    // --- songs ---

    @Test
    void songIsDownloadedAfterPaymentAlsoWhenRenamed() throws Exception {
        long song = generateSong(aliceToken);
        when(aiMusicClient.download("song.midi")).thenReturn("MThd".getBytes());
        mvc.perform(as(aliceToken, get("/api/user/musics/" + song + "/file"))).andExpect(status().isPaymentRequired());

        mvc.perform(json(as(aliceToken, put("/api/user/musics/" + song + "/title")), "{\"title\":\"My song\"}"))
                .andExpect(status().isOk());
        mvc.perform(as(adminToken(), put("/api/admin/musics/" + song + "/purchased"))).andExpect(status().isOk());

        mvc.perform(as(aliceToken, get("/api/user/musics/" + song)))
                .andExpect(jsonPath("$.data.titleResponse").value("My song"))
                .andExpect(jsonPath("$.data.purchasedResponse").value(true));
        mvc.perform(as(aliceToken, get("/api/user/musics/" + song + "/file")))
                .andExpect(status().isOk()).andExpect(content().bytes("MThd".getBytes()));
    }

    // --- payment ---

    @Test
    void bankTransferUnlocksTheSong() throws Exception {
        long song = generateSong(aliceToken);
        String info = mvc.perform(as(aliceToken, get("/api/user/musics/" + song + "/payment")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transferContent").value("MUSIC" + song))
                .andExpect(jsonPath("$.data.qrUrl").value(containsString("MB-0123456789-qr_only.png?amount=10000&addInfo=MUSIC" + song)))
                .andExpect(jsonPath("$.data.purchased").value(false))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(as(bobToken, get("/api/user/musics/" + song + "/payment"))).andExpect(status().isForbidden());

        transfer("Apikey sepay-key", "MBVCB.12." + JsonPath.read(info, "$.data.transferContent") + ".CT tu 099", "in", 10000)
                .andExpect(status().isOk()).andExpect(content().json("{\"success\":true}", true));
        assertThat(isPurchased(song)).isTrue();
    }

    @Test
    void otherTransfersUnlockNothing() throws Exception {
        long song = generateSong(aliceToken);
        String content = "MUSIC" + song;

        transfer("Apikey wrong", content, "in", 10000).andExpect(status().isUnauthorized());
        transfer(null, content, "in", 10000).andExpect(status().isUnauthorized());
        transfer("Apikey sepay-key", content, "in", 9999).andExpect(status().isOk());
        transfer("Apikey sepay-key", content, "out", 10000).andExpect(status().isOk());
        transfer("Apikey sepay-key", content + "0", "in", 10000).andExpect(status().isOk());
        transfer("Apikey sepay-key", "lunch", "in", 10000).andExpect(status().isOk());

        assertThat(isPurchased(song)).isFalse();
    }

    // --- first version of the create API ---

    @Test
    void createMusicReturnsTheSongThatTheJobCompletes() throws Exception {
        String created = createMusic(aliceToken, alice, 1).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1011))
                .andExpect(jsonPath("$.data.titleResponse").value("Clone Title"))
                .andExpect(jsonPath("$.data.composerNameResponse").value(alice))
                .andReturn().getResponse().getContentAsString();
        int song = JsonPath.read(created, "$.data.musicIdResponse");
        createMusic(aliceToken, alice, 1).andExpect(jsonPath("$.data.musicIdResponse").value(song));
        assertThat(balance(aliceToken)).isEqualTo(9);

        worker.runQueue();

        mvc.perform(as(aliceToken, get("/api/user/musics/" + song))).andExpect(jsonPath("$.data.titleResponse").value("song"));
        createMusic(aliceToken, alice, 1).andExpect(jsonPath("$.data.musicIdResponse").value(not(song)));
        assertThat(balance(aliceToken)).isEqualTo(8);
    }

    @Test
    void createMusicLeavesNothingBehindWhenTheJobFails() throws Exception {
        when(aiMusicClient.generateMonotone(anyString())).thenThrow(new AiServiceException("Service down", false, null));
        createMusic(aliceToken, alice, 1).andExpect(status().isOk());

        worker.runQueue();

        assertThat(balance(aliceToken)).isEqualTo(10);
        mvc.perform(as(aliceToken, get("/api/user/musics/my-musics")))
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    void createMusicChecksItsInput() throws Exception {
        createMusic(aliceToken, bob, 1).andExpect(status().isForbidden());
        createMusic(aliceToken, alice, 99).andExpect(status().isNotFound());
        assertThat(balance(aliceToken)).isEqualTo(10);
    }

    // --- helpers ---

    private ResultActions createMusic(String token, String composer, long categoryId) throws Exception {
        return mvc.perform(json(as(token, post("/api/user/musics/create-music")),
                "{\"composerUserName\":\"" + composer + "\",\"categoryId\":" + categoryId + "}"));
    }

    private ResultActions transfer(String authorization, String content, String type, int amount) throws Exception {
        MockHttpServletRequestBuilder request = json(post("/api/payment/sepay-webhook"), """
                {"id":92704,"gateway":"MBBank","transactionDate":"2026-12-31 11:08:33","accountNumber":"0123456789",
                 "subAccount":"","code":null,"content":"%s","transferType":"%s","description":"x",
                 "transferAmount":%d,"accumulated":0,"referenceCode":"FT1"}
                """.formatted(content, type, amount));
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        return mvc.perform(request);
    }

    private boolean isPurchased(long song) {
        return Boolean.TRUE.equals(jdbc.queryForObject("select is_purchased from musics where music_id = ?", Boolean.class, song));
    }

    private long generateSong(String token) throws Exception {
        String response = submit(token, UUID.randomUUID().toString(), 1, null).andReturn().getResponse().getContentAsString();
        worker.runQueue();
        String job = mvc.perform(as(token, get("/api/user/music-jobs/" + JsonPath.read(response, "$.data.jobId"))))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(job, "$.data.musicId")).longValue();
    }

    private ResultActions submit(String token, String key, long categoryId, byte[] midi) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/api/user/music-jobs");
        if (midi != null) {
            request.file(new MockMultipartFile("file", "in.mid", "audio/midi", midi));
        }
        return mvc.perform(as(token, request.param("categoryId", String.valueOf(categoryId)))
                .header("Idempotency-Key", key));
    }

    private List<String> submitTogether(int count, java.util.function.Supplier<String> key) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return submit(aliceToken, key.get(), 1, null).andReturn().getResponse().getContentAsString();
                }));
            }
            start.countDown();
            List<String> responses = new ArrayList<>();
            for (Future<String> future : futures) {
                responses.add(future.get());
            }
            return responses;
        } finally {
            pool.shutdownNow();
        }
    }

    private int balance(String token) throws Exception {
        return JsonPath.read(mvc.perform(as(token, get("/api/user/credits"))).andReturn().getResponse()
                .getContentAsString(), "$.data.balance");
    }

    private ResultActions register(String name) throws Exception {
        return mvc.perform(json(post("/api/auth/register"), registration(name, email(name))));
    }

    private String login(String name) throws Exception {
        String response = mvc.perform(json(post("/api/auth/login"),
                        "{\"emailRequestDTO\":\"" + email(name) + "\",\"passwordRequestDTO\":\"secret\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.tokenAuthenticationResponseDTO");
    }

    private String adminToken() {
        jdbc.update("update users set user_role = 'ADMIN' where user_name = ?", alice);
        return aliceToken;
    }

    private String userId(String name) {
        return jdbc.queryForObject("select bin_to_uuid(user_id) from users where user_name = ?", String.class, name);
    }

    private static String email(String name) {
        return name + "@test.com";
    }

    private static String registration(String name, String email) {
        return """
                {"username":"%s","email":"%s","fullName":"Test","password":"secret","phoneNumber":"1"}
                """.formatted(name, email);
    }

    private static String userRequest(String name, String password) {
        return """
                {"userNameRequestDTO":"%s","emailRequestDTO":"%s","fullNameRequestDTO":"Test",
                 "passwordRequestDTO":"%s","phoneNumberRequestDTO":"1"}
                """.formatted(name, email(name), password);
    }

    private static <B extends MockHttpServletRequestBuilder> B as(String token, B request) {
        request.header("Authorization", "Bearer " + token);
        return request;
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
