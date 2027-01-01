# nginx 처리 시간 로그

nginx 는 사용자의 요청을 먼저 받아 backend 로 넘겨주는 웹 서버입니다. 이 폴더의 설정을 적용하면 nginx 의 접속 로그(요청 기록)에 처리 시간이 함께 남습니다. 요청이 느릴 때 전체 시간(`rt`)과 backend 가 응답한 시간(`urt`)을 비교하면 어디에서 오래 걸렸는지 알 수 있습니다.

아래 순서는 서버 관리자가 서버에서 실행합니다.

1. 로그 모양을 정의한 `team2-logformat.conf` 를 `/etc/nginx/conf.d/` 에 복사합니다.
2. 사이트 설정의 443 `server` 블록(HTTPS 요청을 처리하는 설정 묶음)에 아래 한 줄을 넣습니다. 이 줄이 있으면 상위의 `access_log` 대신 이것만 씁니다.

   ```nginx
   access_log /var/log/nginx/access.log team2_timed;
   ```

3. `sudo nginx -t && sudo systemctl reload nginx` 를 실행합니다. 앞 명령이 설정에 오류가 없는지 검사하고, 통과하면 뒤 명령이 설정을 다시 읽습니다. 연결은 끊기지 않습니다.

되돌리려면 추가한 줄과 복사한 파일을 지우고 3번을 다시 실행합니다.
