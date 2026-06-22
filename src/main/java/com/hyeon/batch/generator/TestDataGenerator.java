package com.hyeon.batch.generator;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;

/**
 * 벤치마크 테스트를 위한 대용량 가상 IoT 센서 수집 파일을 생성하는 발전기 클래스입니다.
 * 외부 파일 공급 없이 로컬 컴파일 시 자동으로 모의 텍스트 데이터를 생성합니다.
 */
public class TestDataGenerator {

    /**
     * 지정된 파일 경로에 지정된 행 수만큼 가상 계측 데이터를 생성합니다.
     * 데이터 포맷: [센서ID],[계측시간],[계측값]
     * 예시: SENSOR_012,2026-06-22 13:15:30.123,0.3452
     */
    public static void generateFile(String filePath, int totalRecords) {
        System.out.println("📝 [Generator] 가상 센서 데이터 파일 생성을 시작합니다... (목표: " + totalRecords + "건)");
        long startTime = System.currentTimeMillis();
        
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        Random random = new Random();
        LocalDateTime baseTime = LocalDateTime.now().minusDays(1);

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath))) {
            for (int i = 0; i < totalRecords; i++) {
                String sensorId = "SENSOR_" + String.format("%03d", random.nextInt(100));
                String dateStr = baseTime.plusSeconds(i).format(formatter);
                double value = -5.0 + (10.0 * random.nextDouble()); // -5.0 ~ 5.0 사이의 변위 수치
                
                writer.write(sensorId + "," + dateStr + "," + String.format("%.4f", value));
                writer.newLine();
            }
            long endTime = System.currentTimeMillis();
            System.out.println("✅ [Generator] 파일 생성 완료: " + filePath + " (" + (endTime - startTime) + "ms 소요)");
        } catch (IOException e) {
            System.err.println("❌ [Generator] 파일 생성 중 예외 발생: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }
}
