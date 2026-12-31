# nginx 처리 시간 로그

1. `team2-logformat.conf` 를 `/etc/nginx/conf.d/` 에 복사한다.
2. 사이트 설정의 443 `server` 블록에 한 줄을 넣는다. 이 줄이 있으면 상위의 `access_log` 대신 이것만 쓴다.

   ```nginx
   access_log /var/log/nginx/access.log team2_timed;
   ```

3. `sudo nginx -t && sudo systemctl reload nginx` (연결이 끊기지 않는다).

되돌리기: 추가한 줄과 복사한 파일을 지우고 3번을 다시 실행한다.
