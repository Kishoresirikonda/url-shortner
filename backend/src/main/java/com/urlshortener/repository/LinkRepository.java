package com.urlshortener.repository;

import com.urlshortener.model.Link;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface LinkRepository extends JpaRepository<Link, Long> {

    Optional<Link> findByCode(String code);

    boolean existsByCode(String code);

    Page<Link> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    @Query(value = "SELECT nextval('links_id_seq')", nativeQuery = true)
    long nextId();

    /** Adds a batch of clicks to a link's persisted counter. */
    @Transactional
    @Modifying
    @Query("update Link l set l.clickCount = l.clickCount + :n where l.code = :code")
    int addClicks(@Param("code") String code, @Param("n") long n);

    /** Returns the number of rows removed (0 if the code does not exist). */
    @Transactional
    @Modifying
    @Query("delete from Link l where l.code = :code")
    int deleteByCode(@Param("code") String code);
}
