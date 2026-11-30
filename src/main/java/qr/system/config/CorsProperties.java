package qr.system.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

@Slf4j
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.cors")
public class CorsProperties {

    private List<String> allowedOrigins = Collections.emptyList();
    private List<String> allowedMethods = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
    private List<String> allowedHeaders = List.of("Authorization", "Content-type", "Accept", "Origin", "X-Requested-With");
    private List<String> exposedHeaders = List.of("Authorization");
    private boolean allowCredentials = true;
    private long maxAge = 3600L;

    @PostConstruct
    public void validateAndNormalize() {
        List<String> source = getAllowedOrigins();
        Stream<String> originStream = (source != null)
                ? source.stream()
                .filter(Objects::nonNull)
                .map(Object::toString)
                : Stream.empty();

        List<String> normalized = originStream
                .flatMap((String entry) -> Arrays.stream(entry.split(",")))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map((String raw) -> normalizeOrigin(raw).toString())
                .distinct()
                .toList();

        if (normalized.isEmpty()) {
            throw new IllegalStateException(
                    "Invalid CORS configuration: 'app.cors.allowed-origins' (APP_CORS_ALLOWED_ORIGINS) must contain at least one valid origin."
            );
        }

        if (allowCredentials && normalized.contains("*")) {
            throw new IllegalStateException(
                    "Invalid CORS configuration: wildcard '*' origin cannot be used when 'allow-credentials' is true."
            );
        }

        this.allowedOrigins = normalized;
        log.info("Configured CORS allowed origins: {}", this.allowedOrigins);
    }

    private Object normalizeOrigin(String origin) {
        if ("*".equals(origin)) {
            return origin;
        }
        try {
            URI uri = URI.create(origin);
            if (uri.getScheme() == null || uri.getHost() == null) {
                throw new IllegalArgumentException("Missing scheme or host in origin: " + origin);
            }
            String scheme = uri.getScheme().toLowerCase();
            String host = uri.getHost().toLowerCase();
            int port = uri.getPort();

            boolean isDefaultPort = ("http".equals(scheme) && port == 80)
                    || ("https".equals(scheme) && port == 443);

            if (port > 0 && !isDefaultPort) {
                return scheme + "://" + host + ":" + port;
            }
            return scheme + "://" + host;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Malformed CORS origin '" + origin + "': " + ex.getMessage(), ex);
        }
    }
}
