package ch.wisv.events.perf;

import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.tasks.OrderTaskScheduler;
import ch.wisv.events.core.webhook.WebhookTaskScheduler;
import jakarta.persistence.EntityManagerFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Performance measurement harness, driven by the measure-page skill (.claude/skills/measure-page).
 *
 * <p>Skipped unless PERF_PATHS is set, so it never runs as part of the normal test suite. It boots the app against an
 * EXISTING local database (schema is never touched), requests each page through MockMvc (controller + DB + Thymeleaf
 * rendering, with open-session-in-view like production), and records SQL statement counts, Hibernate load statistics
 * and timings. Results go to build/perf/&lt;label&gt;.json and .md.
 *
 * <p>Environment: PERF_PATHS (comma separated, e.g. "/administrator/events"), PERF_LABEL, PERF_RUNS, PERF_WARMUP,
 * PERF_GIT, and SPRING_DATASOURCE_URL / _USERNAME / _PASSWORD for the target database.
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = EventsApplicationTest.class,
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                // Never create/drop/alter the schema of the database being measured.
                "spring.jpa.hibernate.ddl-auto=none",
                "spring.jpa.generate-ddl=false",
                "spring.jpa.show-sql=false",
                "spring.jpa.properties.hibernate.generate_statistics=true",
                "spring.jpa.properties.hibernate.session_factory.statement_inspector=ch.wisv.events.perf.CountingStatementInspector",
                "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN",
                "logging.level.web=INFO"
        }
)
@ActiveProfiles("test")
public class PageMeasurementTest {

    /** Scheduled jobs would modify data (expire/delete orders) and pollute the counts; replace them with no-op mocks. */
    @MockitoBean
    private OrderTaskScheduler orderTaskScheduler;

    @MockitoBean
    private WebhookTaskScheduler webhookTaskScheduler;

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    /** Skip before the Spring context is loaded, so normal test runs don't pay for an extra application startup. */
    @BeforeClass
    public static void onlyWhenRequested() {
        String pathsEnv = System.getenv("PERF_PATHS");
        Assume.assumeTrue("PERF_PATHS not set; skipping performance measurement", pathsEnv != null && !pathsEnv.isBlank());
    }

    @Test
    public void measurePages() throws Exception {
        String pathsEnv = System.getenv("PERF_PATHS");

        if (!datasourceUrl.contains("//localhost") && !datasourceUrl.contains("//127.0.0.1")) {
            throw new IllegalStateException("Refusing to measure against a non-local database: " + datasourceUrl);
        }

        List<String> paths = Arrays.stream(pathsEnv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        String label = envOr("PERF_LABEL", "run-" + System.currentTimeMillis());
        int runs = Integer.parseInt(envOr("PERF_RUNS", "10"));
        int warmup = Integer.parseInt(envOr("PERF_WARMUP", "3"));

        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);

        JSONArray pages = new JSONArray();
        for (String path : paths) {
            pages.add(measure(mockMvc, stats, path, runs, warmup));
        }

        JSONObject result = new JSONObject();
        result.put("label", label);
        result.put("timestamp", LocalDateTime.now().toString());
        result.put("git", envOr("PERF_GIT", "unknown"));
        result.put("database", datasourceUrl);
        result.put("runs", runs);
        result.put("warmup", warmup);
        result.put("pages", pages);

        Path outDir = Paths.get("build", "perf");
        Files.createDirectories(outDir);
        Files.writeString(outDir.resolve(label + ".json"), result.toJSONString(), StandardCharsets.UTF_8);
        Files.writeString(outDir.resolve(label + ".md"), toMarkdown(result), StandardCharsets.UTF_8);
        System.out.println(toMarkdown(result));
    }

    @SuppressWarnings("unchecked")
    private JSONObject measure(MockMvc mockMvc, Statistics stats, String path, int runs, int warmup) throws Exception {
        // Cold request (first hit after startup, includes template compilation and cold caches).
        long coldStart = System.nanoTime();
        MvcResult first = mockMvc.perform(get(path)).andReturn();
        double coldMs = (System.nanoTime() - coldStart) / 1_000_000.0;
        int status = first.getResponse().getStatus();

        for (int i = 0; i < warmup; i++) {
            mockMvc.perform(get(path)).andReturn();
        }

        List<Double> timings = new ArrayList<>();
        int bytes = 0;
        for (int i = 0; i < runs; i++) {
            // Reset counters before every run; after the loop they describe exactly one (the last) request.
            stats.clear();
            CountingStatementInspector.reset();
            long start = System.nanoTime();
            MvcResult r = mockMvc.perform(get(path)).andReturn();
            timings.add((System.nanoTime() - start) / 1_000_000.0);
            bytes = r.getResponse().getContentAsByteArray().length;
            status = r.getResponse().getStatus();
        }

        Map<String, Integer> statements = CountingStatementInspector.snapshot();
        int totalStatements = statements.values().stream().mapToInt(Integer::intValue).sum();

        JSONArray topStatements = new JSONArray();
        statements.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(10)
                .forEach(e -> {
                    JSONObject s = new JSONObject();
                    s.put("count", e.getValue());
                    s.put("sql", e.getKey());
                    topStatements.add(s);
                });

        JSONObject entityLoads = new JSONObject();
        Arrays.stream(stats.getEntityNames())
                .map(n -> Map.entry(shortName(n), stats.getEntityStatistics(n).getLoadCount() + stats.getEntityStatistics(n).getFetchCount()))
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> entityLoads.put(e.getKey(), e.getValue()));

        JSONObject collectionFetches = new JSONObject();
        Arrays.stream(stats.getCollectionRoleNames())
                .map(n -> Map.entry(shortName(n), stats.getCollectionStatistics(n).getFetchCount()))
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> collectionFetches.put(e.getKey(), e.getValue()));

        List<Double> sorted = timings.stream().sorted().toList();
        JSONObject timing = new JSONObject();
        timing.put("coldMs", round(coldMs));
        timing.put("minMs", round(sorted.get(0)));
        timing.put("medianMs", round(percentile(sorted, 50)));
        timing.put("p90Ms", round(percentile(sorted, 90)));
        timing.put("maxMs", round(sorted.get(sorted.size() - 1)));

        JSONObject page = new JSONObject();
        page.put("path", path);
        page.put("status", status);
        page.put("responseBytes", bytes);
        page.put("sqlStatements", totalStatements);
        page.put("distinctSqlStatements", statements.size());
        page.put("entitiesLoaded", stats.getEntityLoadCount() + stats.getEntityFetchCount());
        page.put("collectionsFetched", stats.getCollectionFetchCount() + stats.getCollectionLoadCount());
        page.put("timing", timing);
        page.put("entityLoadsByType", entityLoads);
        page.put("collectionFetchesByRole", collectionFetches);
        page.put("topStatements", topStatements);
        return page;
    }

    private static String toMarkdown(JSONObject result) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Page measurement: ").append(result.get("label")).append("\n\n");
        sb.append("git `").append(result.get("git")).append("` · db `").append(result.get("database"))
                .append("` · ").append(result.get("runs")).append(" runs after ").append(result.get("warmup"))
                .append(" warmup · ").append(result.get("timestamp")).append("\n\n");
        sb.append("| Path | Status | SQL stmts | Entities | Collections | Median ms | p90 ms | Cold ms | KB |\n");
        sb.append("|---|---|---|---|---|---|---|---|---|\n");
        for (Object o : (JSONArray) result.get("pages")) {
            JSONObject p = (JSONObject) o;
            JSONObject t = (JSONObject) p.get("timing");
            sb.append("| ").append(p.get("path")).append(" | ").append(p.get("status"))
                    .append(" | ").append(p.get("sqlStatements")).append(" | ").append(p.get("entitiesLoaded"))
                    .append(" | ").append(p.get("collectionsFetched")).append(" | ").append(t.get("medianMs"))
                    .append(" | ").append(t.get("p90Ms")).append(" | ").append(t.get("coldMs"))
                    .append(" | ").append(Math.round(((Number) p.get("responseBytes")).doubleValue() / 1024)).append(" |\n");
        }
        for (Object o : (JSONArray) result.get("pages")) {
            JSONObject p = (JSONObject) o;
            sb.append("\n## ").append(p.get("path")).append("\n\n");
            sb.append("Entity loads: ").append(inline((JSONObject) p.get("entityLoadsByType"))).append("\n\n");
            sb.append("Collection fetches: ").append(inline((JSONObject) p.get("collectionFetchesByRole"))).append("\n\n");
            sb.append("Most repeated SQL (count × statement):\n\n");
            for (Object so : (JSONArray) p.get("topStatements")) {
                JSONObject s = (JSONObject) so;
                String sql = (String) s.get("sql");
                sb.append("- ").append(s.get("count")).append(" × `")
                        .append(sql.length() > 220 ? sql.substring(0, 220) + "…" : sql).append("`\n");
            }
        }
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static String inline(JSONObject map) {
        if (map.isEmpty()) {
            return "none";
        }
        return ((Map<String, Object>) map).entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, Object> e) -> ((Number) e.getValue()).longValue()).reversed())
                .map(e -> e.getKey() + " " + e.getValue())
                .collect(Collectors.joining(", "));
    }

    private static String shortName(String fqn) {
        // "ch.wisv.events.core.model.event.Event.products" -> "Event.products"
        String[] parts = fqn.split("\\.");
        int firstUpper = 0;
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].isEmpty() && Character.isUpperCase(parts[i].charAt(0))) {
                firstUpper = i;
                break;
            }
        }
        return String.join(".", Arrays.copyOfRange(parts, firstUpper, parts.length));
    }

    private static double percentile(List<Double> sorted, int pct) {
        int idx = (int) Math.ceil(pct / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(idx, sorted.size() - 1)));
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static String envOr(String key, String fallback) {
        String v = System.getenv(key);
        return v == null || v.isBlank() ? fallback : v;
    }
}
