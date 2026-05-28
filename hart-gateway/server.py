import socket
import struct
import time
import logging
import random

logging.basicConfig(level=logging.INFO, format='%(asctime)s - %(message)s')

# 진석 님의 고정밀 센서 데이터
SENSOR_DATA = [
    0.022780273109674454, 0.02690768428146839, 0.019691605120897293, 
    0.015416556037962437, 0.03029172495007515, 0.06589578837156296, 0.11253084242343903
]

def build_hart_ip_packet(seq_num, sensor_val, battery, status):
    """
    HART-IP 표준 명세 규격에 맞게 헤더와 복합 데이터 패킷 빌드
    """
    # 1. Payload 구성: 센서값(Float:4B) + 단위코드(Byte:1B) + 배터리(Float:4B) + 장치상태(Byte:1B)
    payload = struct.pack('>fBfB', sensor_val, 0x39, battery, status)
    
    # 2. HART-IP 헤더 구성 (8 바이트)
    # Version(0x01), MsgType(0x03:Response), Status(0x00), SeqNum(1B), ByteCount(2B), Reserved(2B)
    header_length = 8
    byte_count = header_length + len(payload)
    header = struct.pack('>BBBBHH', 0x01, 0x03, 0x00, seq_num, byte_count, 0x0000)
    
    return header + payload

def run_server():
    server = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    server.bind(('0.0.0.0', 5094))
    server.listen(5)
    logging.info("✅ Centero 가상 게이트웨이(HART-IP 서버)가 5094 포트에서 구동되었습니다.")
    
    data_idx = 0
    while True:
        client_sock, addr = server.accept()
        logging.info(f"📱 모니터링 시스템({addr})이 게이트웨이에 연결되었습니다.")
        
        try:
            while True:
                request = client_sock.recv(1024)
                if not request or len(request) < 8:
                    break
                
                # 요청 헤더에서 시퀀스 번호 추출
                _, _, _, seq_num, _, _ = struct.unpack('>BBBBHH', request[:8])
                
                # 입체적 데이터 준비
                current_value = SENSOR_DATA[data_idx % len(SENSOR_DATA)]
                
                # 배터리는 80.0 ~ 100.0 사이에서 랜덤하게 요동치도록 설정
                battery_level = round(random.uniform(80.0, 100.0), 1)
                
                # 기본 상태는 정상(0x00)
                device_status = 0x00
                
                # 만약 센서 데이터 수치가 높으면(누수 징후) 장치 상태 코드 변경 시뮬레이션
                if current_value > 0.05:
                    device_status = 0x04 # 0x04: 위험 (Warning)
                elif random.random() < 0.1:
                    device_status = random.choice([0x01, 0x02, 0x08])
                
                # 패킷 조립 및 전송
                response_packet = build_hart_ip_packet(seq_num, current_value, battery_level, device_status)
                client_sock.sendall(response_packet)
                
                logging.info(f"HART-IP 전송 | 값: {current_value:.6f} | 배터리: {battery_level}% | 상태: {hex(device_status)}")
                data_idx += 1
                # time.sleep(1)
        except Exception as e:
            logging.error(f"통신 중 끊김: {e}")
        finally:
            client_sock.close()

if __name__ == "__main__":
    run_server()