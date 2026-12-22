package com.order_processing_system.repository;


    import com.order_processing_system.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
    import jakarta.persistence.LockModeType;
    import org.springframework.data.jpa.repository.Lock;
    import org.springframework.data.jpa.repository.Query;
    import org.springframework.data.repository.query.Param;

    import java.util.Optional;

    public interface ProductRepository extends JpaRepository<Product, Long> {
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT p FROM Product p WHERE p.id = :id")
        Optional<Product> findByIdForUpdate(@Param("id") Long id);

    }

