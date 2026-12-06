package com.shivam.shop_app.product;

import com.shivam.shop_app.product.dto.ProductRequest;
import com.shivam.shop_app.product.entity.Product;
import com.shivam.shop_app.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17-alpine")
                    .withDatabaseName("minishop_test")
                    .withUsername("test_user")
                    .withPassword("test_pass");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @LocalServerPort
    private int port;

    private RestClient restClient;

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();

        this.restClient = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                // 4xx/5xx par exception throw na kare, taaki ResponseEntity status check kar sakein
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                })
                .build();
    }

    @Test
    void shouldCreateProduct() {
        ProductRequest request = new ProductRequest(
                "TEST-001",
                "Test Laptop",
                "Integration test product",
                new BigDecimal("55000.00")
        );

        ResponseEntity<Map> response = restClient.post()
                .uri("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toEntity(Map.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("TEST-001", response.getBody().get("sku"));
        assertEquals("Test Laptop", response.getBody().get("name"));
    }

    @Test
    void shouldReturnProductById() {
        Product saved = productRepository.save(
                new Product(
                        "TEST-002",
                        "Test Phone",
                        "Test description",
                        new BigDecimal("25000.00")
                )
        );

        ResponseEntity<Map> response = restClient.get()
                .uri("/api/v1/products/{id}", saved.getId())
                .retrieve()
                .toEntity(Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("TEST-002", response.getBody().get("sku"));
    }

    @Test
    void shouldReturn404WhenProductDoesNotExist() {
        ResponseEntity<Map> response = restClient.get()
                .uri("/api/v1/products/999999")
                .retrieve()
                .toEntity(Map.class);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void shouldRejectDuplicateSku() {
        ProductRequest request = new ProductRequest(
                "DUPLICATE-001",
                "First Product",
                "Description",
                new BigDecimal("1000.00")
        );

        restClient.post()
                .uri("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();

        ResponseEntity<Map> response = restClient.post()
                .uri("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toEntity(Map.class);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }

    @Test
    void shouldRejectNegativePrice() {
        ProductRequest request = new ProductRequest(
                "INVALID-001",
                "Invalid Product",
                "Negative price test",
                new BigDecimal("-100.00")
        );

        ResponseEntity<Map> response = restClient.post()
                .uri("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toEntity(Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void shouldDeleteProduct() {
        Product saved = productRepository.save(
                new Product(
                        "DELETE-001",
                        "Delete Product",
                        "Delete test",
                        new BigDecimal("100.00")
                )
        );

        ResponseEntity<Void> response = restClient.delete()
                .uri("/api/v1/products/{id}", saved.getId())
                .retrieve()
                .toBodilessEntity();

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertFalse(productRepository.existsById(saved.getId()));
    }

    @Test
    void shouldReturnPaginatedProducts() {

        for (int i = 1; i <= 12; i++) {
            productRepository.save(
                    new Product(
                            "PAGE-" + i,
                            "Product " + i,
                            "Pagination test",
                            new BigDecimal("1000.00")
                    )
            );
        }

        ResponseEntity<Map> response = restClient.get().uri("/api/v1/products?page=0&size=5")
                .retrieve()
                .toEntity(Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());

        Map body = response.getBody();

        assertNotNull(body);
        assertEquals(5, ((java.util.List<?>) body.get("content")).size());
        assertEquals(12, ((Number) body.get("totalElements")).intValue());
        assertEquals(3, ((Number) body.get("totalPages")).intValue());
    }

}
