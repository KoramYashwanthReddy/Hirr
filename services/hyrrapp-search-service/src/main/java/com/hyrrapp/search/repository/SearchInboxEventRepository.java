package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.SearchInboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SearchInboxEventRepository extends JpaRepository<SearchInboxEvent, String> {
}
