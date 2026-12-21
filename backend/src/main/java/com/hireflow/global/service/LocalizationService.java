package com.hireflow.global.service;

import com.hireflow.global.entity.LocalizationBundle;
import com.hireflow.global.repository.LocalizationBundleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.*;

/**
 * Global localization & DST-safe timezone formatting service.
 * Always stores instants in UTC; converts strictly at presentation/notification time
 * using the user's explicit timezone (falling back to organization default, then UTC).
 */
@Service
public class LocalizationService {

    public static final Set<String> SUPPORTED_LOCALES = Set.of(
            "en-US", "en-GB", "es-ES", "fr-FR", "de-DE", "hi-IN", "ja-JP"
    );

    public record LocalizedTimestampDto(
            String utcIso,
            String localFormatted,
            String localIso,
            String timezone,
            String locale,
            boolean dstActive,
            String utcOffset
    ) {}

    public record LocalizedCurrencyDto(
            long amountCents,
            String currency,
            String locale,
            String formatted
    ) {}

    private final LocalizationBundleRepository bundleRepo;

    public LocalizationService(LocalizationBundleRepository bundleRepo) {
        this.bundleRepo = bundleRepo;
    }

    public String validateLocale(String localeCode) {
        if (localeCode == null || localeCode.isBlank()) {
            return "en-US";
        }
        String normalized = localeCode.trim();
        if (SUPPORTED_LOCALES.contains(normalized)) {
            return normalized;
        }
        // Match language tag gracefully
        String lang = normalized.split("[-_]")[0].toLowerCase(Locale.ROOT);
        return switch (lang) {
            case "es" -> "es-ES";
            case "fr" -> "fr-FR";
            case "de" -> "de-DE";
            case "hi" -> "hi-IN";
            case "ja" -> "ja-JP";
            default -> "en-US";
        };
    }

    public ZoneId validateTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return ZoneId.of("UTC");
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (Exception ex) {
            return ZoneId.of("UTC");
        }
    }

    public LocalizedTimestampDto formatTimestamp(Instant utcInstant, String timezone, String localeCode) {
        Instant instant = utcInstant != null ? utcInstant : Instant.now();
        ZoneId zone = validateTimezone(timezone);
        String validLocale = validateLocale(localeCode);
        Locale locale = Locale.forLanguageTag(validLocale);

        ZonedDateTime zdt = instant.atZone(zone);
        DateTimeFormatter formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(locale);
        boolean dst = zone.getRules().isDaylightSavings(instant);

        return new LocalizedTimestampDto(
                instant.toString(),
                zdt.format(formatter),
                zdt.toOffsetDateTime().toString(),
                zone.getId(),
                validLocale,
                dst,
                zdt.getOffset().getId()
        );
    }

    public LocalizedCurrencyDto formatCurrency(long amountCents, String currencyCode, String localeCode) {
        String validLocale = validateLocale(localeCode);
        Locale locale = Locale.forLanguageTag(validLocale);
        String safeCurrency = (currencyCode == null || currencyCode.isBlank()) ? "USD" : currencyCode.trim().toUpperCase(Locale.ROOT);
        Currency currency;
        try {
            currency = Currency.getInstance(safeCurrency);
        } catch (Exception ex) {
            currency = Currency.getInstance("USD");
            safeCurrency = "USD";
        }
        NumberFormat nf = NumberFormat.getCurrencyInstance(locale);
        nf.setCurrency(currency);
        double major = amountCents / Math.pow(10, currency.getDefaultFractionDigits());
        return new LocalizedCurrencyDto(amountCents, safeCurrency, validLocale, nf.format(major));
    }

    @Transactional(readOnly = true)
    public Map<String, String> getMessages(String localeCode, String channel) {
        String validLocale = validateLocale(localeCode);
        String safeChannel = (channel == null || channel.isBlank()) ? "UI" : channel.trim().toUpperCase(Locale.ROOT);
        Map<String, String> messages = new LinkedHashMap<>();
        // Load English baseline first, then overlay requested locale
        for (LocalizationBundle b : bundleRepo.findByLocaleCodeAndChannelOrderByMessageKeyAsc("en-US", safeChannel)) {
            messages.put(b.getMessageKey(), b.getMessageValue());
        }
        if (!"en-US".equals(validLocale)) {
            for (LocalizationBundle b : bundleRepo.findByLocaleCodeAndChannelOrderByMessageKeyAsc(validLocale, safeChannel)) {
                messages.put(b.getMessageKey(), b.getMessageValue());
            }
        }
        return messages;
    }

    @Transactional
    public LocalizationBundle upsertMessage(String localeCode, String channel, String key, String value) {
        String validLocale = validateLocale(localeCode);
        String safeChannel = (channel == null || channel.isBlank()) ? "UI" : channel.trim().toUpperCase(Locale.ROOT);
        LocalizationBundle bundle = bundleRepo.findByLocaleCodeAndMessageKeyAndChannel(validLocale, key, safeChannel)
                .orElseGet(() -> {
                    LocalizationBundle b = new LocalizationBundle();
                    b.setLocaleCode(validLocale);
                    b.setMessageKey(key);
                    b.setChannel(safeChannel);
                    return b;
                });
        bundle.setMessageValue(value);
        bundle.setUpdatedAt(Instant.now());
        return bundleRepo.save(bundle);
    }

    public String renderTemplate(String template, Map<String, String> vars) {
        if (template == null) return "";
        String rendered = template;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            rendered = rendered.replace("{" + e.getKey() + "}", e.getValue() != null ? e.getValue() : "");
        }
        return rendered;
    }
}
