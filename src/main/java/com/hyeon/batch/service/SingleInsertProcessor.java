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
 * ❌ 매 행마다 단건 INSERT 및 Auto-Commit을 수행하는 레거시 파일 처리기 클래스입니다.
 * DB 커넥션 및 커밋의 오버헤드를 그대로 수용하는 전형적인 성능 병목 구조입니다.
 */
public class SingleInsertProcessor {

    public static void process(String filePath) {
        System.out.println("🚨 1. 단건 INSERT 프로세스 가동 (Auto-Commit: ON)");
        long startTime = System.currentTimeMillis();

        String insertSQL = "INSERT INTO sensor_data (sensor_id, measured_at, value) VALUES (?, ?, ?)";
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        long successCount = 0;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(insertSQL);
             BufferedReader reader = new BufferedReader(new FileReader(filePath))) {

            // 기본값인 Auto-Commit 상태 활성화 보장
            conn.setAutoCommit(true);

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

                // 매번 DB에 전송하여 단건 실행
                pstmt.executeUpdate();
                successCount++;
                
                // 실행 진행률 로그 간소화 출력
                if (successCount % 10000 == 0) {
                    System.out.println("   -> [" + successCount + "건] DB 적재 진행 중...");
                }
            }

            long endTime = System.currentTimeMillis();
            System.out.println("✅ [Single Insert] 작업 종료! 총 " + successCount + "건 적재 완료.");
            System.out.println("⏱️ [Single Insert] 소요 시간: " + (endTime - startTime) + "ms");

        } catch (SQLException | IOException e) {
            System.err.println("❌ [Single Insert] 오류 발생: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }
}
