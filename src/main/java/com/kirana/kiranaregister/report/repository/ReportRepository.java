package com.kirana.kiranaregister.report.repository;

import com.kirana.kiranaregister.report.ReportEntity;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReportRepository extends MongoRepository<ReportEntity, UUID> {

    /**
     * MongoRepository supports query derivation just like JPA
     */
    Optional<ReportEntity> findByIdAndRequestedBy(
            UUID id,
            Integer requestedBy
    );
}