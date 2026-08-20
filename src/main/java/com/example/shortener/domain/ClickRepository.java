package com.example.shortener.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClickRepository extends JpaRepository<ClickEvent, Long> {
    long countByAlias(String alias);
    List<ClickEvent> findTop20ByAliasOrderByClickedAtDesc(String alias);
}
