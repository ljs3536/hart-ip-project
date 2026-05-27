package com.hartip.monitoring_app.hartip.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;

@Service
public class HartIpService {

    private float latestSensorValue = 0.0f;
    private float batteryLevel = 100.0f;
    private int deviceStatus = 0;

    private Socket socket;
    private OutputStream out;
    private InputStream in;
    private byte seqNum = 0;

    public HartIpService() {
        connectToGateway();
    }

    private void connectToGateway() {
        try {
            // docker-compose의 서비스 호스트명과 HART-IP 포트로 연결
            this.socket = new Socket("hart-gateway", 5094);
            this.out = socket.getOutputStream();
            this.in = socket.getInputStream();
            System.out.println("✅ HART-IP 게이트웨이 서버에 성공적으로 연동되었습니다.");
        } catch (Exception e) {
            System.out.println("❌ 게이트웨이 연결 실패. 재시도 예정: " + e.getMessage());
        }
    }

    @Scheduled(fixedRate = 1000)
    public void pollHartIpData() {
        try {
            if (socket == null || socket.isClosed() || !socket.isConnected()) {
                connectToGateway();
                return;
            }

            // 1. HART-IP Request Packet 빌드 (헤더 8바이트)
            byte[] request = new byte[8];
            request[0] = 0x01; // Version
            request[1] = 0x02; // MsgType (Request)
            request[2] = 0x00;
            request[3] = seqNum++; // Sequence
            request[4] = 0x00; request[5] = 0x08; // Total Length (8 bytes)
            request[6] = 0x00; request[7] = 0x00;

            out.write(request);
            out.flush();

            // 2. Response Header 수신 및 전체 길이 파악
            byte[] headerBuffer = new byte[8];
            int readBytes = in.read(headerBuffer);
            if (readBytes < 8) return;

            ByteBuffer headerJson = ByteBuffer.wrap(headerBuffer);
            headerJson.position(4);
            int totalLength = headerJson.getShort() & 0xFFFF;

            // 3. Payload 데이터 수신
            byte[] payloadBuffer = new byte[totalLength - 8];
            in.read(payloadBuffer);

            // 4. 구조화된 복합 데이터 디코딩 (Decoding & Parsing)
            ByteBuffer payload = ByteBuffer.wrap(payloadBuffer);

            latestSensorValue = payload.getFloat();      // 4바이트 정밀 센서 데이터 복원
            byte unitCode = payload.get();               // 1바이트 단위 정보
            batteryLevel = payload.getFloat();           // 4바이트 진단 데이터 (배터리)
            deviceStatus = payload.get() & 0xFF;         // 1바이트 장치 에러/경고 상태 코드

            System.out.println(String.format("HART-IP 수신 성공 -> 측정값: %.6f | 배터리: %.1f%% | 상태로그: 0x%02X",
                    latestSensorValue, batteryLevel, deviceStatus));

        } catch (Exception e) {
            System.out.println("데이터 폴링 실패: " + e.getMessage());
            try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        }
    }

    public float getLatestSensorValue() { return latestSensorValue; }
    public float getBatteryLevel() { return batteryLevel; }
    public int getDeviceStatus() { return deviceStatus; }
}