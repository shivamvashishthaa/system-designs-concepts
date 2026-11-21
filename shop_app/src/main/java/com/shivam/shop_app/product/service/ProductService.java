package com.shivam.shop_app.product.service;

import com.shivam.shop_app.common.exception.DuplicateSkuException;
import com.shivam.shop_app.common.exception.ResourceNotFoundException;
import com.shivam.shop_app.product.dto.ProductPageResponse;
import com.shivam.shop_app.product.dto.ProductRequest;
import com.shivam.shop_app.product.dto.ProductResponse;
import com.shivam.shop_app.product.entity.Product;
import com.shivam.shop_app.product.repository.ProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public ProductResponse create(ProductRequest request) {

        if (productRepository.existsBySku(request.sku())) {
            throw new DuplicateSkuException(
                    "Product SKU already exists: " + request.sku());
        }

        Product product = new Product(
                request.sku(),
                request.name(),
                request.description(),
                request.price()
        );

        return toResponse(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with id: " + id));

        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAll() {
        return productRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> search(String name) {
        return productRepository
                .findByNameContainingIgnoreCase(name)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public ProductResponse update(Long id, ProductRequest request) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with id: " + id));

        product.update(
                request.name(),
                request.description(),
                request.price(),
                true
        );

        return toResponse(productRepository.save(product));
    }

    public void delete(Long id) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with id: " + id));

        productRepository.delete(product);
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.isActive(),
                product.getCreatedAt()
        );
    }


    @Transactional(readOnly = true)
    public ProductPageResponse getAll(
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        Pageable pageable = createPageable(
                page, size, sortBy, direction
        );

        Page<Product> productPage =
                productRepository.findAll(pageable);

        return toPageResponse(productPage);
    }

    @Transactional(readOnly = true)
    public ProductPageResponse search(
            String name,
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        Pageable pageable = createPageable(
                page, size, sortBy, direction
        );

        Page<Product> productPage =
                productRepository.findByNameContainingIgnoreCase(
                        name, pageable
                );

        return toPageResponse(productPage);
    }

    private Pageable createPageable(
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page number cannot be negative"
            );
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }

        if (!java.util.Set.of(
                "id", "name", "price", "createdAt", "sku"
        ).contains(sortBy)) {
            throw new IllegalArgumentException(
                    "Unsupported sort field: " + sortBy
            );
        }

        Sort.Direction sortDirection;

        try {
            sortDirection = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "Direction must be asc or desc"
            );
        }

        Sort sort = Sort.by(sortDirection, sortBy);

        return PageRequest.of(page, size, sort);
    }

    private ProductPageResponse toPageResponse(
            Page<Product> productPage
    ) {
        return new ProductPageResponse(
                productPage.getContent()
                        .stream()
                        .map(this::toResponse)
                        .toList(),
                productPage.getNumber(),
                productPage.getSize(),
                productPage.getTotalElements(),
                productPage.getTotalPages(),
                productPage.isLast()
        );
    }



}

