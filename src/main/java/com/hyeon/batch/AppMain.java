package com.hyeon.batch;

import com.hyeon.batch.db.DatabaseConfig;
import com.hyeon.batch.generator.TestDataGenerator;
import com.hyeon.batch.service.BatchInsertProcessor;
import com.hyeon.batch.service.ParallelBatchProcessor;
import com.hyeon.batch.service.SingleInsertProcessor;

import java.io.File;

/**
 * 대용량 데이터 배치 적재 및 JDBC Bulk Insert 최적화 데모 어플리케이션의 진입점입니다.
 * 30,000건의 대형 센서 수집 파일을 파싱하고 3가지 적재 방식(단건 vs 배치 vs 병렬배치)의
 * 성능 및 리소스 처리 효율성을 객관적으로 측정합니다.
 */
public class AppMain {
    private static final String TEMP_FILE_PATH = "sensor_data_temp.txt";
    private static final int RECORD_COUNT = 30000; // 테스트할 레코드 건수 (성능 비교를 위해 30,000건 최적화)

    public static void main(String[] args) {
        System.out.println("==================================================================");
        System.out.println("📊 Batch Insertion & JDBC Bulk Loading Optimization Benchmark");
        System.out.println("==================================================================");

        // 1. DB 초기화 (테이블 생성)
        DatabaseConfig.initializeDatabase();

        // 2. 벤치마크용 임시 파일 생성
        TestDataGenerator.generateFile(TEMP_FILE_PATH, RECORD_COUNT);

        try {
            // ==========================================
            // [시나리오 1] 단건 INSERT (Auto Commit)
            // ==========================================
            DatabaseConfig.truncateTable();
            SingleInsertProcessor.process(TEMP_FILE_PATH);
            System.out.println("👉 최종 적재 건수: " + DatabaseConfig.getCount() + "건");
            System.out.println("------------------------------------------------------------------");

            // ==========================================
            // [시나리오 2] JDBC Batch Insert (수동 커밋 및 addBatch)
            // ==========================================
            DatabaseConfig.truncateTable();
            BatchInsertProcessor.process(TEMP_FILE_PATH);
            System.out.println("👉 최종 적재 건수: " + DatabaseConfig.getCount() + "건");
            System.out.println("------------------------------------------------------------------");

            // ==========================================
            // [시나리오 3] 멀티스레드 병렬 배치 INSERT (Multi-threaded Executor)
            // ==========================================
            DatabaseConfig.truncateTable();
            ParallelBatchProcessor.process(TEMP_FILE_PATH);
            System.out.println("👉 최종 적재 건수: " + DatabaseConfig.getCount() + "건");
            System.out.println("------------------------------------------------------------------");

        } finally {
            // 3. 테스트 임시 파일 청소
            File file = new File(TEMP_FILE_PATH);
            if (file.exists() && file.delete()) {
                System.out.println("🗑️ [Cleaner] 테스트 임시 파일(" + TEMP_FILE_PATH + ")이 안전하게 정리되었습니다.");
            }
            System.out.println("\n==================================================================");
            System.out.println("👋 벤치마크가 완료되었습니다. 상세 설계 분석은 README.md를 참조하세요.");
            System.out.println("==================================================================");
        }
    }
}
