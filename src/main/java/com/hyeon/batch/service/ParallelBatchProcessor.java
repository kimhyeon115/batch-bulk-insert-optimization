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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * ⚡ 멀티스레드 기반 병렬 배치 적재(Parallel Batch Insert) 프로세서 클래스입니다.
 * 대량의 데이터를 청크(Chunk) 단위로 분할하여 다중 스레드에서 병렬로
 * 각각의 DB 커넥션을 맺고 Batch Insert를 독립적으로 수행합니다.
 */
public class ParallelBatchProcessor {
    private static final int THREAD_COUNT = 4;   // 스레드 풀 개수
    private static final int BATCH_SIZE = 5000;   // 스레드당 배치 처리 크기

    public static void process(String filePath) {
        System.out.println("⚡ 3. 멀티스레드 병렬 배치 INSERT 프로세스 가동 (스레드 수: " + THREAD_COUNT + ")");
        long startTime = System.currentTimeMillis();

        // 1. 대용량 파일을 메모리로 읽어 스레드별 청크 리스트 구성
        List<String> allLines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.trim().isEmpty()) {
                    allLines.add(line);
                }
            }
        } catch (IOException e) {
            System.err.println("파일 읽기 오류: " + e.getMessage());
            throw new RuntimeException(e);
        }

        int totalRecords = allLines.size();
        int chunkSize = (int) Math.ceil((double) totalRecords / THREAD_COUNT);
        
        System.out.println("   -> [Parallel] 전체 데이터 " + totalRecords + "건을 " + THREAD_COUNT + "개 스레드용 청크로 분할 (청크당 약 " + chunkSize + "건)");

        // 2. 고정 크기의 스레드 풀 생성
        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);

        // 3. 각 스레드에 분할된 작업 할당
        for (int i = 0; i < THREAD_COUNT; i++) {
            final int threadId = i;
            final int startIdx = i * chunkSize;
            final int endIdx = Math.min(startIdx + chunkSize, totalRecords);

            if (startIdx >= totalRecords) break;

            final List<String> subList = allLines.subList(startIdx, endIdx);

            executor.submit(() -> {
                String insertSQL = "INSERT INTO sensor_data (sensor_id, measured_at, value) VALUES (?, ?, ?)";
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                
                Connection conn = null;
                try {
                    conn = DatabaseConfig.getConnection();
                    conn.setAutoCommit(false); // 수동 커밋

                    try (PreparedStatement pstmt = conn.prepareStatement(insertSQL)) {
                        int count = 0;
                        for (String line : subList) {
                            String[] parts = line.split(",");
                            if (parts.length < 3) continue;

                            String sensorId = parts[0];
                            LocalDateTime measuredAt = LocalDateTime.parse(parts[1], formatter);
                            double value = Double.parseDouble(parts[2]);

                            pstmt.setString(1, sensorId);
                            pstmt.setTimestamp(2, Timestamp.valueOf(measuredAt));
                            pstmt.setDouble(3, value);
                            
                            pstmt.addBatch();
                            count++;

                            if (count % BATCH_SIZE == 0) {
                                pstmt.executeBatch();
                                conn.commit();
                            }
                        }

                        // 남은 데이터 전송
                        if (count % BATCH_SIZE != 0) {
                            pstmt.executeBatch();
                            conn.commit();
                        }
                    } catch (SQLException e) {
                        if (conn != null) {
                            conn.rollback();
                        }
                        System.err.println("❌ [Thread-" + threadId + "] DB 처리 실패 및 롤백 실행: " + e.getMessage());
                    }
                } catch (Exception e) {
                    System.err.println("❌ [Thread-" + threadId + "] 에러: " + e.getMessage());
                } finally {
                    if (conn != null) {
                        try {
                            conn.close();
                        } catch (SQLException e) {
                            System.err.println("스레드 자원 닫기 실패: " + e.getMessage());
                        }
                    }
                }
            });
        }

        // 4. 모든 스레드 작업이 완료될 때까지 대기
        executor.shutdown();
        try {
            if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
                System.err.println("⚠️ [Parallel] 대기 시간 초과로 일부 스레드가 정상 종료되지 못했습니다.");
            }
        } catch (InterruptedException e) {
            System.err.println("⚠️ [Parallel] 스레드 풀 대기 중 인터럽트 예외 발생");
            Thread.currentThread().interrupt();
        }

        long endTime = System.currentTimeMillis();
        System.out.println("✅ [Parallel Insert] 모든 병렬 배치 스레드가 완료되었습니다.");
        System.out.println("⏱️ [Parallel Insert] 총 소요 시간: " + (endTime - startTime) + "ms");
    }
}
