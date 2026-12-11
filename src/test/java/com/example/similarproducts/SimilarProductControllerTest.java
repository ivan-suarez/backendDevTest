package com.example.similarproducts;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SimilarProductControllerTest {

    private static final String BASE_URL = "http://localhost:3001";
    private static final String SHIRT =
            """
            {"id":"1","name":"Shirt","price":9.99,"availability":true}
            """;
    private static final String DRESS =
            """
            {"id":"2","name":"Dress","price":19.99,"availability":true}
            """;

    private MockRestServiceServer upstream;
    private MockMvc mvc;
    private final ExecutorService detailExecutor = Executors.newFixedThreadPool(3);

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        upstream = MockRestServiceServer.bindTo(builder).build();
        ProductApiClient client = new ProductApiClient(builder, BASE_URL);
        mvc = MockMvcBuilders.standaloneSetup(
                new SimilarProductController(new SimilarProductService(client, detailExecutor, Duration.ofSeconds(4))))
                .build();
    }

    @AfterEach
    void shutDownExecutor() {
        detailExecutor.shutdownNow();
    }

    @Test
    void fetchesEachDistinctDetailInSimilarityOrder() throws Exception {
        upstream.expect(requestTo(BASE_URL + "/product/3/similarids"))
                .andRespond(withSuccess("[1,2,1]", MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/1"))
                .andRespond(withSuccess(SHIRT, MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/2"))
                .andRespond(withSuccess(DRESS, MediaType.APPLICATION_JSON));

        mvc.perform(get("/product/3/similar"))
                .andExpect(status().isOk())
                .andExpect(content().json("[" + SHIRT + "," + DRESS + "]", JsonCompareMode.STRICT));
        upstream.verify();
    }

    @Test
    void keepsSuccessfulDetailsWhenAnotherDetailTimesOut() throws Exception {
        upstream.expect(requestTo(BASE_URL + "/product/3/similarids"))
                .andRespond(withSuccess("[1,2]", MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/1"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));
        upstream.expect(requestTo(BASE_URL + "/product/2"))
                .andRespond(withSuccess(DRESS, MediaType.APPLICATION_JSON));

        mvc.perform(get("/product/3/similar"))
                .andExpect(status().isOk())
                .andExpect(content().json("[" + DRESS + "]", JsonCompareMode.STRICT));
        upstream.verify();
    }

    @Test
    void returnsEmptyListWhenThereAreNoSimilarIds() throws Exception {
        upstream.expect(requestTo(BASE_URL + "/product/1/similarids"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        mvc.perform(get("/product/1/similar"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
        upstream.verify();
    }

    @Test
    void returnsBadGatewayWhenSimilarIdsLookupReturnsInternalServerError() throws Exception {
        upstream.expect(requestTo(BASE_URL + "/product/1/similarids"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        mvc.perform(get("/product/1/similar"))
                .andExpect(status().isBadGateway());
        upstream.verify();
    }

    @Test
    void returnsNotFoundWhenSimilarIdsLookupReturnsNotFound() throws Exception {
        upstream.expect(requestTo(BASE_URL + "/product/999/similarids"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        mvc.perform(get("/product/999/similar"))
                .andExpect(status().isNotFound());
        upstream.verify();
    }

    @Test
    void returnsBadGatewayWhenAllSimilarProductDetailsFail() throws Exception {
        upstream.expect(requestTo(BASE_URL + "/product/1/similarids"))
                .andRespond(withSuccess("[2,3]", MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/2"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        upstream.expect(requestTo(BASE_URL + "/product/3"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        mvc.perform(get("/product/1/similar"))
                .andExpect(status().isBadGateway());
        upstream.verify();
    }

    @ParameterizedTest
    @CsvSource({"4, 5, NOT_FOUND", "5, 6, INTERNAL_SERVER_ERROR"})
    void returnsSuccessfulDetailsInOrderWhenOneDetailFails(
            String productId, String failingDetailId, HttpStatus upstreamStatus) throws Exception {
        upstream.expect(requestTo(BASE_URL + "/product/" + productId + "/similarids"))
                .andRespond(withSuccess("[1,2," + failingDetailId + "]", MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/1"))
                .andRespond(withSuccess(SHIRT, MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/2"))
                .andRespond(withSuccess(DRESS, MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/" + failingDetailId))
                .andRespond(withStatus(upstreamStatus));

        mvc.perform(get("/product/{productId}/similar", productId))
                .andExpect(status().isOk())
                .andExpect(content().json("[" + SHIRT + "," + DRESS + "]", JsonCompareMode.STRICT));
        upstream.verify();
    }
}
