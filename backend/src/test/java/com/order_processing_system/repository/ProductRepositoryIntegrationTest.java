


package com.order_processing_system.repository;

import com.order_processing_system.entity.Product;
import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProductRepositoryIntegrationTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldSaveAndRetrieveProductFromDatabase() {

        // Step 1: Create a product
        Product product = new Product();
        product.setName("Gaming Mouse");
        product.setPrice(new BigDecimal("1500.00"));
        product.setStock(10);

        // Step 2: Save the product
        Product savedProduct = productRepository.save(product);

        Long productId = savedProduct.getId();

        // Step 3: Send pending SQL to MySQL
        entityManager.flush();

        // Step 4: Clear Hibernate's persistence context
        entityManager.clear();

        // Step 5: Retrieve the product again
        Optional<Product> result =
                productRepository.findById(productId);

        // Step 6: Verify the product exists
        assertTrue(result.isPresent());

        // Step 7: Verify its details
        Product foundProduct = result.get();

        assertEquals("Gaming Mouse", foundProduct.getName());

        assertEquals(
                0,
                new BigDecimal("1500.00")
                        .compareTo(foundProduct.getPrice())
        );

        assertEquals(10, foundProduct.getStock());
    }

    @Test
    void shouldUpdateProductStockUsingDirtyChecking() {

        // Step 1: Create a product
        Product product = new Product();
        product.setName("Gaming Mouse");
        product.setPrice(new BigDecimal("1500.00"));
        product.setStock(10);

        // Step 2: Save the product
        Product savedProduct = productRepository.save(product);

        Long productId = savedProduct.getId();

        // Step 3: Flush and clear
        entityManager.flush();
        entityManager.clear();

        // Step 4: Load product from MySQL
        Product existingProduct = productRepository.findById(productId)
                .orElseThrow();

        // Step 5: Update stock
        existingProduct.setStock(7);

        // Step 6: Flush the update to MySQL
        entityManager.flush();

        // Step 7: Clear persistence context
        entityManager.clear();

        // Step 8: Retrieve product again
        Product updatedProduct = productRepository.findById(productId)
                .orElseThrow();

        // Step 9: Verify updated stock
        assertEquals(7, updatedProduct.getStock());
    }

    @Test
    void shouldDeleteProductFromDatabase() {

        // Step 1: Create a product
        Product product = new Product();
        product.setName("Gaming Mouse");
        product.setPrice(new BigDecimal("1500.00"));
        product.setStock(10);

        // Step 2: Save product
        Product savedProduct = productRepository.save(product);

        Long productId = savedProduct.getId();

        // Step 3: Flush and clear
        entityManager.flush();
        entityManager.clear();

        // Step 4: Verify product exists before deletion
        assertTrue(productRepository.existsById(productId));

        // Step 5: Delete the product
        productRepository.deleteById(productId);

        // Step 6: Execute pending DELETE in MySQL
        entityManager.flush();

        // Step 7: Clear Hibernate persistence context
        entityManager.clear();

        // Step 8: Search for the deleted product
        Optional<Product> result =
                productRepository.findById(productId);

        // Step 9: Verify product no longer exists
        assertTrue(result.isEmpty());
    }

}
