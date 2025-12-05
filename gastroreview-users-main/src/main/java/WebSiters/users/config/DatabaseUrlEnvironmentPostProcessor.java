package WebSiters.users.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;

public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String DATABASE_URL_ENV = "DATABASE_URL";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String dbUrl = System.getenv(DATABASE_URL_ENV);
        if (dbUrl == null || dbUrl.isBlank()) {
            // nothing to do
            return;
        }

        // If it's already a JDBC url, just set it
        if (dbUrl.startsWith("jdbc:")) {
            Map<String, Object> props = new HashMap<>();
            props.put("spring.datasource.url", dbUrl);
            props.putIfAbsent("spring.datasource.driver-class-name", "org.postgresql.Driver");
            props.putIfAbsent("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
            environment.getPropertySources().addFirst(new MapPropertySource("databaseUrlProps", props));
            return;
        }

        // Parse DATABASE_URL like: postgres://user:pass@host:port/dbname[?params]
        try {
            URI uri = new URI(dbUrl);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.startsWith("postgres") || scheme.startsWith("postgresql"))) {
                return;
            }

            String userInfo = uri.getUserInfo();
            String username = null;
            String password = null;
            if (userInfo != null) {
                String[] parts = userInfo.split(":", 2);
                username = parts[0];
                if (parts.length > 1) password = parts[1];
            }

            String host = uri.getHost();
            int port = uri.getPort();
            String path = uri.getPath(); // includes leading '/'
            String query = uri.getQuery();

            StringBuilder jdbc = new StringBuilder();
            jdbc.append("jdbc:postgresql://");
            jdbc.append(host);
            if (port != -1) jdbc.append(":").append(port);
            if (path != null) jdbc.append(path);
            // Determine sslmode: use DATABASE_SSLMODE env var if present, otherwise default to 'require'
            String envSslMode = System.getenv("DATABASE_SSLMODE");
            String sslmode = (envSslMode != null && !envSslMode.isBlank()) ? envSslMode : "require";
            if (query != null && !query.isBlank()) {
                jdbc.append("?").append(query);
                if (!query.contains("sslmode")) {
                    jdbc.append("&sslmode=").append(sslmode);
                }
            } else {
                jdbc.append("?sslmode=").append(sslmode);
            }

            Map<String, Object> props = new HashMap<>();
            props.put("spring.datasource.url", jdbc.toString());
            if (username != null) props.put("spring.datasource.username", username);
            if (password != null) props.put("spring.datasource.password", password);
            props.putIfAbsent("spring.datasource.driver-class-name", "org.postgresql.Driver");
            props.putIfAbsent("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");

            environment.getPropertySources().addFirst(new MapPropertySource("databaseUrlProps", props));

        } catch (URISyntaxException e) {
            // ignore and do nothing
        }
    }
}
