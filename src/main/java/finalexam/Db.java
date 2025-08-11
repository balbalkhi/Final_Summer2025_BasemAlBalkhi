package finalexam;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Db {
    // Base host URL (no schema here)
    private static final String HOST = "jdbc:mysql://localhost:3306/";
    // Schema name for the exam
    private static final String SCHEMA = "finalexamdb";
    // Full URL that includes our schema
    private static final String URL = HOST + SCHEMA + "?serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false";

    // Your MySQL credentials:
    private static final String USER = "root";
    private static final String PASS = "Basem123";

    private Db() {}

    /** Get a connection to our schema */
    public static Connection get() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }

    /** Create schema and tables if they don't exist. Call once at app start. */
    public static void init() {
        // 1) Ensure the schema exists
        try (Connection rootConn = DriverManager.getConnection(HOST, USER, PASS);
             Statement s = rootConn.createStatement()) {
            s.executeUpdate("CREATE DATABASE IF NOT EXISTS " + SCHEMA);
        } catch (SQLException e) {
            throw new RuntimeException("Cannot create schema: " + e.getMessage(), e);
        }

        // 2) Create the required tables if they don't exist
        try (Connection c = get(); Statement s = c.createStatement()) {
            // Applicants table
            s.executeUpdate("""
                CREATE TABLE IF NOT EXISTS applicant (
                  id BIGINT PRIMARY KEY AUTO_INCREMENT,
                  fullname VARCHAR(50) NOT NULL,
                  contact VARCHAR(10) NOT NULL
                ) ENGINE=InnoDB;
            """);

            // Employment application table
            s.executeUpdate("""
                CREATE TABLE IF NOT EXISTS employment_application (
                  id BIGINT PRIMARY KEY AUTO_INCREMENT,
                  applicant_id BIGINT NOT NULL,
                  highest_education VARCHAR(32) NOT NULL,
                  apply_date DATE NOT NULL,
                  salary DECIMAL(10,2) NOT NULL,
                  CONSTRAINT fk_app FOREIGN KEY (applicant_id) REFERENCES applicant(id)
                    ON DELETE CASCADE
                ) ENGINE=InnoDB;
            """);
        } catch (SQLException e) {
            throw new RuntimeException("Cannot create tables: " + e.getMessage(), e);
        }
    }
}
