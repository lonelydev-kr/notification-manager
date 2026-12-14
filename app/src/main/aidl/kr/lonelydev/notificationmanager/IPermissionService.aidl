package kr.lonelydev.notificationmanager;

import android.os.Bundle;

// Shizuku UserService(shell uid 프로세스)에서 구현되는 인터페이스
interface IPermissionService {
    // Shizuku 규약: 서비스 종료용 예약 트랜잭션 코드
    void destroy() = 16777114;

    // 명령 실행. 결과 Bundle: "exitCode"(int), "stdout"(String), "stderr"(String)
    Bundle execute(in String[] command) = 1;
}
