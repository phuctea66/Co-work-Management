# SPEC5C: Mốc 5C — Đóng gói Docker Full-Stack (PostgreSQL + Backend + Frontend/Nginx) & README

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Đóng gói Backend Spring Boot bằng multi-stage `backend/Dockerfile` gọn nhẹ (build bằng Maven + Java 17, chạy runtime bằng JRE 17 với non-root user).
- Đóng gói Frontend React (Vite) bằng multi-stage `frontend/Dockerfile` (build tĩnh bằng Node, phục vụ qua Nginx kèm SPA fallback `try_files` để F5 tại `/boards/:boardId` không bị `404` và reverse proxy `/api/` sang `backend:8080`).
- Cập nhật nhỏ `frontend/src/api/client.js` (dùng toán tử `??` thay vì `||` cho `VITE_API_BASE_URL`) để bản chạy trong Docker dùng được `baseURL` rỗng `""` (gọi cùng origin qua Nginx proxy) mà vẫn giữ nguyên mặc định `http://localhost:8080` khi chạy local `npm run dev`.
- Mở rộng `docker-compose.yml` ở thư mục gốc để chạy trọn bộ 3 service (`postgres`, `backend`, `frontend`) kèm `healthcheck` và thứ tự khởi động chuẩn (`postgres` healthy -> `backend` healthy -> `frontend`), đồng thời vẫn tương thích lệnh chạy riêng DB `docker compose up -d postgres` khi phát triển local.
- Tạo `.env.example` ở thư mục gốc và viết `README.md` rõ ràng, đầy đủ để người khác clone repo về làm theo là chạy được ngay.

### KHÔNG làm trong mốc này
- KHÔNG sửa bất kỳ file Java, SQL Flyway hay `application.yml` nào trong `backend/src/` (giữ nguyên toàn bộ logic và 60/60 test đã chốt).
- KHÔNG thêm tính năng ứng dụng mới (không WebSocket, không Swagger, không Spring Actuator, không HTTPS/Let's Encrypt, không CI/CD GitHub Actions).
- KHÔNG hardcode mật khẩu production hay commit file `.env` thật vào Git.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Tạo mới
- `backend/Dockerfile`
- `backend/.dockerignore`
- `frontend/Dockerfile`
- `frontend/.dockerignore`
- `frontend/nginx.conf`
- `.env.example`
- `README.md`

### Chỉnh sửa
- `docker-compose.yml`
- `frontend/src/api/client.js` *(chỉ sửa đúng biểu thức fallback `VITE_API_BASE_URL` sang `??`)*
- `.gitignore` *(tạo mới nếu repo gốc chưa có, hoặc chỉ bổ sung bỏ qua `.env` và `review-*.txt`)*
- `.agent/rules/PROJECT.md` *(chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 5C / hoàn tất bản v1 sau khi toàn bộ tiêu chí nghiệm thu đạt)*

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Backend Docker (`backend/Dockerfile`, `backend/.dockerignore`)
- `backend/.dockerignore`: bỏ qua `target/`, `.git`, `*.md`, `.DS_Store`.
- `backend/Dockerfile` (multi-stage):
  - **Stage `build`:** dùng `maven:3.9-eclipse-temurin-17-alpine`, `WORKDIR /app`. Copy `pom.xml` trước và chạy `mvn -B dependency:go-offline` để tận dụng Docker layer cache; sau đó copy `src/` và chạy `mvn -B clean package -DskipTests`.
  - **Stage `runtime`:** dùng `eclipse-temurin:17-jre-alpine`, `WORKDIR /app`. Tạo non-root user (`addgroup -S app && adduser -S app -G app`), copy `target/*.jar` thành `/app/app.jar`, cấp quyền cho user `app`, chuyển sang `USER app`, `EXPOSE 8080`, chạy `ENTRYPOINT ["java", "-jar", "/app/app.jar"]`.

### 3.2. Frontend Docker & Nginx (`frontend/Dockerfile`, `frontend/.dockerignore`, `frontend/nginx.conf`, `frontend/src/api/client.js`)
- `frontend/src/api/client.js`:
  - Đổi cấu hình `baseURL` từ `import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'` sang `import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'` (đảm bảo khi build Docker với `VITE_API_BASE_URL=""` thì Axios gọi đường dẫn tương đối `/api/...` qua Nginx; còn khi chạy `npm run dev` không có biến môi trường thì vẫn dùng `http://localhost:8080`).
- `frontend/.dockerignore`: bỏ qua `node_modules/`, `dist/`, `.env`, `.env.local`, `.git`.
- `frontend/nginx.conf`:
  - Lắng nghe cổng `80`, `root /usr/share/nginx/html;`, `index index.html;`.
  - Block `location /api/`:
    - `proxy_pass http://backend:8080;`
    - `proxy_http_version 1.1;`
    - Truyền đủ header `Host $host`, `X-Real-IP $remote_addr`, `X-Forwarded-For $proxy_add_x_forwarded_for`, `X-Forwarded-Proto $scheme`.
  - Block `location /`:
    - `try_files $uri $uri/ /index.html;` (đảm bảo React Router hoạt động bình thường khi người dùng tải lại trang tại `/boards` hoặc `/boards/1`).
- `frontend/Dockerfile` (multi-stage):
  - **Stage `build`:** dùng `node:20-alpine` (hoặc `node:22-alpine`), `WORKDIR /app`. Copy `package.json` và `package-lock.json`, chạy `npm ci`. Copy toàn bộ mã nguồn, khai báo `ARG VITE_API_BASE_URL=""` và `ENV VITE_API_BASE_URL=$VITE_API_BASE_URL`, chạy `npm run build`.
  - **Stage `runtime`:** dùng `nginx:1.27-alpine`, copy `nginx.conf` vào `/etc/nginx/conf.d/default.conf`, copy `/app/dist` vào `/usr/share/nginx/html`, `EXPOSE 80`, giữ CMD mặc định của Nginx.

### 3.3. Docker Compose & Biến môi trường (`docker-compose.yml`, `.env.example`)
- `.env.example`: khai báo rõ và có chú thích ngắn cho:
  - `POSTGRES_DB=taskboard`
  - `POSTGRES_USER=taskboard`
  - `POSTGRES_PASSWORD=taskboard`
  - `POSTGRES_PORT=5432`
  - `BACKEND_PORT=8080`
  - `FRONTEND_PORT=5173`
  - `JWT_SECRET=change-this-secret-key-to-at-least-32-characters`
  - `JWT_EXPIRATION_MS=86400000`
  - `CORS_ALLOWED_ORIGINS=http://localhost:5173`
- `docker-compose.yml` (mọi biến đều có giá trị mặc định an toàn theo cú pháp `${VAR:-default}` nên chạy được ngay kể cả khi người dùng chưa tạo file `.env`):
  1. **`postgres`:** giữ nguyên `image: postgres:16-alpine`, `container_name: taskboard-postgres`, port `${POSTGRES_PORT:-5432}:5432`, volume `postgres_data:/var/lib/postgresql/data`, `healthcheck` dùng `pg_isready -U ${POSTGRES_USER:-taskboard} -d ${POSTGRES_DB:-taskboard}`.
  2. **`backend`:** `build: ./backend`, `container_name: taskboard-backend`, `depends_on: postgres: condition: service_healthy`, port `${BACKEND_PORT:-8080}:8080`, biến môi trường `DB_URL: jdbc:postgresql://postgres:5432/${POSTGRES_DB:-taskboard}`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (mặc định >= 32 ký tự), `JWT_EXPIRATION_MS`, `CORS_ALLOWED_ORIGINS`, `healthcheck` dùng `["CMD-SHELL", "nc -z 127.0.0.1 8080 || exit 1"]` (`interval: 10s`, `timeout: 5s`, `retries: 10`, `start_period: 25s`), `restart: unless-stopped`.
  3. **`frontend`:** `build: { context: ./frontend, args: { VITE_API_BASE_URL: "" } }`, `container_name: taskboard-frontend`, `depends_on: backend: condition: service_healthy`, port `${FRONTEND_PORT:-5173}:80`, `restart: unless-stopped`.

### 3.4. Tài liệu dự án (`README.md`)
Viết `README.md` rõ ràng, súc tích bằng tiếng Việt, gồm đủ 7 mục:
1. **Giới thiệu & Tính năng chính:** đăng ký/đăng nhập JWT, quản lý bảng/cột/thẻ Kanban, kéo thả mượt với `dnd-kit` + optimistic update/rollback + giãn cách vị trí `1000`/rebalance, làm việc nhóm (mời thành viên theo email, phân quyền `OWNER`/`MEMBER`, giao việc `assignee`, hạn chót `dueDate`).
2. **Công nghệ sử dụng:** Java 17, Spring Boot 3.4, Spring Security (JWT Stateless), Spring Data JPA, PostgreSQL 16 + Flyway, React (Vite) + Tailwind CSS v4 + `dnd-kit` + `lucide-react`, Docker + Nginx.
3. **Chạy nhanh toàn bộ hệ thống bằng Docker (Khuyên dùng):** yêu cầu Docker Desktop/Docker Engine, các lệnh `docker compose up --build -d`, địa chỉ truy cập `http://localhost:5173`, kiểm tra log và lệnh dừng (`docker compose down` / `docker compose down -v`).
4. **Cấu hình biến môi trường:** hướng dẫn copy `.env.example` sang `.env`, lưu ý `JWT_SECRET` phải từ 32 ký tự trở lên.
5. **Chạy chế độ phát triển (Local Dev):** yêu cầu Java 17, Node.js 20+, Docker; chạy riêng `docker compose up -d postgres`, chạy Backend (`./mvnw spring-boot:run` / `mvnw.cmd spring-boot:run`) và Frontend (`npm install && npm run dev`).
6. **Chạy kiểm thử & build:** hướng dẫn chạy bộ 60 integration/unit test Backend (`cd backend && ./mvnw test`) và build Frontend (`cd frontend && npm run build`).
7. **Tổng hợp API chính & Cấu trúc thư mục:** bảng tóm tắt các nhóm endpoint (`/api/auth`, `/api/boards`, `/api/boards/{boardId}/members`, `/api/boards/{boardId}/lists`, `/api/lists/{listId}/cards`, `/api/cards/{cardId}`, `/api/cards/{cardId}/move`) và cây thư mục chính của repo.

### 3.5. Trường hợp lỗi bắt buộc xử lý đúng
- **Backend khởi động trước khi PostgreSQL sẵn sàng:** `depends_on: condition: service_healthy` chặn khởi động sớm, không bị crash lặp vòng vì lỗi kết nối DB.
- **Tải lại trang (`F5`) tại route sâu như `http://localhost:5173/boards/1` trong container Nginx:** không trả về `404 Not Found` của Nginx mà phục vụ `index.html` nhờ `try_files`.
- **Gọi API từ trình duyệt trong Docker:** đi qua `http://localhost:5173/api/...` -> Nginx proxy sang `http://backend:8080/api/...`, không bị lỗi `ERR_CONNECTION_REFUSED` hay lỗi CORS kể cả khi đổi `FRONTEND_PORT`.
- **Chạy local dev (`npm run dev`) sau khi sửa `client.js`:** không bị hỏng kết nối tới `http://localhost:8080`.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Build và khởi chạy toàn bộ 3 container bằng 1 lệnh duy nhất:**
   - Lệnh: `docker compose up --build -d && docker compose ps`
   - Đạt khi: `taskboard-postgres` và `taskboard-backend` đạt trạng thái `Up (healthy)`, `taskboard-frontend` ở trạng thái `Up` trên cổng `5173`.
   - Kiểm tra log Backend: `docker compose logs backend` xác nhận Flyway + Hibernate `validate` pass và `Started TaskboardApplication`.
2. **Kiểm chứng SPA fallback & Reverse Proxy Nginx qua `curl`:**
   - `curl -I http://localhost:5173` -> `200 OK`.
   - `curl -I http://localhost:5173/boards/1` -> `200 OK` (SPA fallback hoạt động, không phải `404`).
   - `curl -i http://localhost:5173/api/auth/me` -> `401 Unauthorized` trả JSON `ErrorResponse` từ Backend qua Nginx proxy.
3. **Kiểm chứng End-to-End ngay trên bản chạy Docker (`http://localhost:5173`):**
   - Thực hiện 1 vòng luồng chính trên trình duyệt kết nối thẳng tới container Docker: đăng ký tài khoản -> tạo bảng -> tạo cột & thẻ -> kéo thả thẻ -> tải lại trang (`F5` tại `/boards/:boardId`) -> xác nhận thứ tự và dữ liệu giữ nguyên trong PostgreSQL.
4. **Không làm vỡ chế độ Local Dev và bộ test Backend:**
   - Dừng container `backend` và `frontend` (`docker compose stop backend frontend`), giữ `postgres` chạy.
   - Chạy `cd backend && ./mvnw test` -> vẫn pass `60/60`.
   - Chạy `cd frontend && npm run build` -> pass, không lỗi.
5. **Dọn dữ liệu test & kiểm tra phạm vi:**
   - Xóa dữ liệu test thủ công khỏi PostgreSQL (nếu có) và dừng stack gọn gàng theo hướng dẫn.
   - Kiểm tra `git status`: chỉ có đúng các file trong mục 2; không sửa code Java hay `V1__init_schema.sql`; không commit `.env`; `.agent/rules/PROJECT.md` được cập nhật ngắn gọn trạng thái hoàn thành Mốc 5C (hoàn tất bản v1).
