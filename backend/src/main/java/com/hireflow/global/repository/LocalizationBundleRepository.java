package com.hireflow.global.repository;

import com.hireflow.global.entity.LocalizationBundle;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LocalizationBundleRepository extends JpaRepository<LocalizationBundle, Long> {
    List<LocalizationBundle> findByLocaleCodeAndChannelOrderByMessageKeyAsc(String localeCode, String channel);
    Optional<LocalizationBundle> findByLocaleCodeAndMessageKeyAndChannel(String localeCode, String messageKey, String channel);
}
