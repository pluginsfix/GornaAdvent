package pluginsfix.gornaadvent.config;

import java.nio.file.Path;
import java.util.Objects;

public record StorageSettings(StorageType type, Path sqliteFile, MysqlSettings mysql) {

    public StorageSettings {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(sqliteFile, "sqliteFile");
        Objects.requireNonNull(mysql, "mysql");
    }

    public record MysqlSettings(
            String host,
            int port,
            String database,
            String username,
            String password,
            int poolSize,
            long connectTimeoutMillis,
            boolean useSsl) {

        public MysqlSettings {
            Objects.requireNonNull(host, "host");
            Objects.requireNonNull(database, "database");
            Objects.requireNonNull(username, "username");
            Objects.requireNonNull(password, "password");
        }
    }
}
