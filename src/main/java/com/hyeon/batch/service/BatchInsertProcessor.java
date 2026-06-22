package com.hyeon.batch.service;

import com.hyeon.batch.db.DatabaseConfig;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 🛡️ JDBC Batch Insert 최적화 및 트랜잭션 수동 커밋을 수행하는 프로세서 클래스입니다.
 * addBatch()를 통해 여러 개의 쿼리를 버퍼링하여 네트워크 왕복(Network Round-trip)과 커밋 횟수를 줄입니다.
 */
public class BatchInsertProcessor {
    private static final int BATCH_SIZE = 5000; // 배치 크기 설정

    public static void process(String filePath) {
        System.out.println("🛡️ 2. JDBC Batch INSERT 프로세스 가동 (수동 커밋 및 addBatch 적용)");
        long startTime = System.currentTimeMillis();

        String insertSQL = "INSERT INTO sensor_data (sensor_id, measured_at, value) VALUES (?, ?, ?)";
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        long successCount = 0;
        int batchCount = 0;

        Connection conn = null;
        try {
            conn = DatabaseConfig.getConnection();
            // 수동 커밋 모드로 설정하여 매 쿼리마다 디스크 I/O 커밋이 발생하지 않도록 차단
            conn.setAutoCommit(false);

            try (PreparedStatement pstmt = conn.prepareStatement(insertSQL);
                 BufferedReader reader = new BufferedReader(new FileReader(filePath))) {

                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.trim().isEmpty()) continue;

                    String[] parts = line.split(",");
                    if (parts.length < 3) continue;

                    String sensorId = parts[0];
                    LocalDateTime measuredAt = LocalDateTime.parse(parts[1], formatter);
                    double value = Double.parseDouble(parts[2]);

                    pstmt.setString(1, sensorId);
                    pstmt.setTimestamp(2, Timestamp.valueOf(measuredAt));
                    pstmt.setDouble(3, value);

                    // 배치 대기열에 쿼리 적재
                    pstmt.addBatch();
                    successCount++;
                    batchCount++;

                    // 설정된 배치 크기 단위로 데이터베이스로 일괄 전송
                    if (batchCount >= BATCH_SIZE) {
                        pstmt.executeBatch();
                        conn.commit(); // 배치 주기별 커밋 실행
                        batchCount = 0;
                    }
                }

                // 배치 크기에 차지 못하고 남아 있는 잔여 데이터 최종 일괄 전송
                if (batchCount > 0) {
                    pstmt.executeBatch();
                    conn.commit();
                }

                long endTime = System.currentTimeMillis();
                System.out.println("✅ [Batch Insert] 작업 종료! 총 " + successCount + "건 적재 완료.");
                System.out.println("⏱️ [Batch Insert] 소요 시간: " + (endTime - startTime) + "ms");

            } catch (SQLException | IOException e) {
                // 하나라도 예외가 발생할 경우 트랜잭션 전체 롤백
                if (conn != null) {
                    try {
                        System.err.println("🔄 [Batch Insert] 오류 감지로 인한 트랜잭션 롤백 실행.");
                        conn.rollback();
                    } catch (SQLException ex) {
                        System.err.println("롤백 중 에러: " + ex.getMessage());
                    }
                }
                throw e;
            }
        } catch (Exception e) {
            System.err.println("❌ [Batch Insert] 치명적 예외 발생: " + e.getMessage());
            throw new RuntimeException(e);
        } finally {
            if (conn != null) {
                try {
                    conn.close();
                } catch (SQLException e) {
                    System.err.println("자원 닫기 오류: " + e.getMessage());
                }
            }
        }
    }
}
