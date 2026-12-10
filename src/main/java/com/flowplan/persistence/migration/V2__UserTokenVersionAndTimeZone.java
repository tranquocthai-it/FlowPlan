package com.flowplan.persistence.migration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * ARCH-09: thêm {@code fp_users.token_version} (SEC-07) và {@code fp_users.time_zone} (ARCH-08).
 *
 * <p>Viết bằng Java thay vì SQL vì database tạo giữa SEC-07 và ARCH-09 có thể đã có cột (code cũ tự thêm), và MySQL
 * không hỗ trợ {@code ADD COLUMN IF NOT EXISTS}: kiểm tra qua metadata JDBC rồi mới thêm.
 */
public class V2__UserTokenVersionAndTimeZone extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws SQLException {
        Connection conn = context.getConnection();
        try (Statement st = conn.createStatement()) {
            addColumnIfMissing(conn, st, "token_version", "INT DEFAULT 0 NOT NULL");
            addColumnIfMissing(conn, st, "time_zone", "VARCHAR(64)");
        }
    }

    private static void addColumnIfMissing(Connection conn, Statement st, String column, String definition)
            throws SQLException {
        if (!hasColumn(conn, column)) {
            st.executeUpdate("ALTER TABLE fp_users ADD COLUMN " + column + " " + definition);
        }
    }

    private static boolean hasColumn(Connection conn, String column) throws SQLException {
        for (String table : new String[] {"fp_users", "FP_USERS"}) {
            try (ResultSet columns = conn.getMetaData().getColumns(conn.getCatalog(), null, table, null)) {
                while (columns.next()) {
                    if (column.equalsIgnoreCase(columns.getString("COLUMN_NAME"))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
