package com.hyeon.batch.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 인메모리 H2 데이터베이스 연결 설정 및 데이터 테이블 초기화를 담당하는 유틸리티 클래스입니다.
 * 별도의 외부 데이터베이스 설치 없이 로컬 환경에서 즉각적인 벤치마크 수행을 지원합니다.
 */
public class DatabaseConfig {
    // 다중 스레드 테스트 시 DB 잠금을 최소화하기 위해 MVCC 모드를 활성화한 메모리 DB 연결 URL
    private static final String JDBC_URL = "jdbc:h2:mem:batch_demo;DB_CLOSE_DELAY=-1;MVCC=TRUE";
    private static final String USER = "sa";
    private static final String PASSWORD = "";

    /**
     * H2 인메모리 데이터베이스에 대한 커넥션을 가져옵니다.
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(JDBC_URL, USER, PASSWORD);
    }

    /**
     * 벤치마크에 사용할 계측 센서 데이터 테이블을 생성합니다.
     */
    public static void initializeDatabase() {
        String createTableSQL = "CREATE TABLE IF NOT EXISTS sensor_data (" +
                "id IDENTITY PRIMARY KEY, " +
                "sensor_id VARCHAR(50) NOT NULL, " +
                "measured_at TIMESTAMP NOT NULL, " +
                "value DOUBLE NOT NULL" +
                ")";

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableSQL);
            System.out.println("✅ [Database] H2 인메모리 테이블 'sensor_data'가 초기화되었습니다.");
        } catch (SQLException e) {
            System.err.println("❌ [Database] 데이터베이스 초기화 중 오류 발생: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    /**
     * 벤치마크 실행 후 테이블의 기존 데이터를 깨끗이 비웁니다.
     */
    public static void truncateTable() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("TRUNCATE TABLE sensor_data");
        } catch (SQLException e) {
            System.err.println("❌ [Database] 테이블 초기화 중 오류 발생: " + e.getMessage());
        }
    }
    
    /**
     * 테이블에 적재된 데이터의 총 건수를 확인합니다.
     */
    public static long getCount() {
        String query = "SELECT COUNT(*) FROM sensor_data";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             var rs = stmt.executeQuery(query)) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            System.err.println("❌ [Database] 데이터 카운트 조회 중 오류: " + e.getMessage());
        }
        return 0;
    }
}
