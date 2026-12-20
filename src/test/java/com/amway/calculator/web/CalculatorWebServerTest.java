package com.amway.calculator.web;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

class CalculatorWebServerTest {

    private CalculatorWebServer server;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        server = new CalculatorWebServer(0);
        server.start();
        client = HttpClient.newHttpClient();
        baseUrl = "http://127.0.0.1:" + server.getPort();
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    @Test
    @DisplayName("健康檢查與互動前端 HTML 在根路徑與 /calculator 子路徑皆可存取")
    void shouldServeHealthAndHtmlAtRootAndCalculatorPrefix() throws Exception {
        HttpResponse<String> health = get("/calculator/health", "s1");
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).contains("\"UP\"");
        assertThat(health.headers().firstValue("X-Content-Type-Options")).contains("nosniff");

        HttpResponse<String> htmlRoot = get("/", "s1");
        assertThat(htmlRoot.statusCode()).isEqualTo(200);
        assertThat(htmlRoot.body()).contains("Simple Calculator");

        HttpResponse<String> htmlPrefix = get("/calculator", "s1");
        assertThat(htmlPrefix.statusCode()).isEqualTo(200);
        assertThat(htmlPrefix.body()).contains("Simple Calculator");
    }

    @Test
    @DisplayName("完整 API 運算流程：四則運算、無損 Undo/Redo、清除與重設")
    void shouldExecuteFullCalculationAndUndoRedoFlow() throws Exception {
        HttpResponse<String> init = get("/calculator/api/state", "session-a");
        assertThat(init.statusCode()).isEqualTo(200);
        assertThat(init.body()).contains("\"displayResult\":\"0\"");

        HttpResponse<String> div = post("/calculator/api/calculate",
                "{\"left\":\"1\",\"op\":\"DIVIDE\",\"right\":\"3\"}", "session-a");
        assertThat(div.statusCode()).isEqualTo(200);
        assertThat(div.body()).contains("\"displayResult\":\"0.333333\"");
        assertThat(div.body()).contains("\"result\":\"0.3333333333\"");

        HttpResponse<String> add = post("/calculator/api/apply",
                "{\"op\":\"ADD\",\"operand\":\"2\"}", "session-a");
        assertThat(add.statusCode()).isEqualTo(200);
        assertThat(add.body()).contains("\"displayResult\":\"2.333333\"");

        HttpResponse<String> sub = post("/calculator/api/apply",
                "{\"op\":\"SUBTRACT\",\"operand\":\"1\"}", "session-a");
        assertThat(sub.statusCode()).isEqualTo(200);
        assertThat(sub.body()).contains("\"displayResult\":\"1.333333\"");

        HttpResponse<String> mul = post("/calculator/api/apply",
                "{\"op\":\"MULTIPLY\",\"operand\":\"0\"}", "session-a");
        assertThat(mul.statusCode()).isEqualTo(200);
        assertThat(mul.body()).contains("\"displayResult\":\"0\"");

        HttpResponse<String> undo = post("/calculator/api/undo", "{}", "session-a");
        assertThat(undo.statusCode()).isEqualTo(200);
        assertThat(undo.body()).contains("\"displayResult\":\"1.333333\"");
        assertThat(undo.body()).contains("\"canRedo\":true");

        HttpResponse<String> redo = post("/calculator/api/redo", "{}", "session-a");
        assertThat(redo.statusCode()).isEqualTo(200);
        assertThat(redo.body()).contains("\"displayResult\":\"0\"");

        HttpResponse<String> clear = post("/calculator/api/clear", "{}", "session-a");
        assertThat(clear.statusCode()).isEqualTo(200);

        HttpResponse<String> reset = post("/calculator/api/reset", "{}", "session-a");
        assertThat(reset.statusCode()).isEqualTo(200);
        assertThat(reset.body()).contains("\"undoCount\":0");
    }

    @Test
    @DisplayName("異常與邊界處理：除零、無效運算子、空 Undo 與未知路徑皆回傳正確狀態碼")
    void shouldHandleErrorsAndInvalidRoutesCleanly() throws Exception {
        HttpResponse<String> divZero = post("/calculator/api/apply",
                "{\"op\":\"DIVIDE\",\"operand\":\"0.00\"}", "err-sess");
        assertThat(divZero.statusCode()).isEqualTo(400);
        assertThat(divZero.body()).contains("error");

        HttpResponse<String> badOp = post("/calculator/api/apply",
                "{\"op\":\"POWER\",\"operand\":\"2\"}", "err-sess");
        assertThat(badOp.statusCode()).isEqualTo(400);

        HttpResponse<String> emptyOp = post("/calculator/api/apply", "{}", "err-sess");
        assertThat(emptyOp.statusCode()).isEqualTo(400);

        HttpResponse<String> emptyUndo = post("/calculator/api/undo", "{}", "err-sess");
        assertThat(emptyUndo.statusCode()).isEqualTo(400);

        HttpResponse<String> notFound = get("/calculator/api/unknown", null);
        assertThat(notFound.statusCode()).isEqualTo(404);

        assertThat(CalculatorWebServer.normalizePath("")).isEqualTo("/");
        assertThat(CalculatorWebServer.normalizePath("/calculator/")).isEqualTo("/");
        assertThat(CalculatorWebServer.parseSimpleJsonObject("")).isEmpty();
    }

    private HttpResponse<String> get(String path, String sessionId) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path)).GET();
        if (sessionId != null) {
            builder.header("X-Session-Id", sessionId);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body, String sessionId) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (sessionId != null) {
            builder.header("X-Session-Id", sessionId);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
