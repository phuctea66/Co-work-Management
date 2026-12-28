# SPEC: Mốc 1 — Khung Spring Boot, PostgreSQL Docker & Flyway V1

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Khởi tạo dự án Spring Boot 3.x (Java 17, Maven Wrapper) trong thư mục `backend/` với package gốc `com.taskboard`.
- Tạo `docker-compose.yml` ở thư mục gốc để chạy PostgreSQL trên cổng mặc định `5432`.
- Kết nối Spring Boot với PostgreSQL, bật Flyway và giữ `spring.jpa.hibernate.ddl-auto=validate`.
- Viết file migration đầu tiên `V1__init_schema.sql` tạo đủ 5 bảng lõi: `users`, `boards`, `board_members`, `lists`, `cards` (khóa `BIGINT`, có sẵn `board_members.role`, `lists.position`, `cards.assignee_id`, `cards.due_date`).
- Đảm bảo ứng dụng khởi động sạch trên cổng `8080`, `./mvnw test` pass và PostgreSQL có đủ 5 bảng sau migration.

### KHÔNG làm trong mốc này
- KHÔNG viết JPA Entity, Repository, Service, Controller, DTO hay `@RestControllerAdvice`.
- KHÔNG cấu hình Spring Security Filter Chain, JWT, BCrypt, CORS hay API đăng ký/đăng nhập (để sang Mốc 2).
- KHÔNG tạo bất kỳ file nào trong `frontend/`.
- KHÔNG dùng H2/in-memory database, KHÔNG đổi `ddl-auto` sang `update`/`create`/`create-drop`.
- KHÔNG cài đặt thêm tính năng ngoài phạm vi (WebSocket, Swagger, Actuator mở rộng, seed data mẫu).

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Tạo mới
- `docker-compose.yml`
- `backend/pom.xml`
- `backend/.gitignore`
- `backend/mvnw`
- `backend/mvnw.cmd`
- `backend/.mvn/wrapper/maven-wrapper.properties`
- `backend/src/main/java/com/taskboard/TaskboardApplication.java`
- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/db/migration/V1__init_schema.sql`
- `backend/src/test/java/com/taskboard/TaskboardApplicationTests.java`

### Chỉnh sửa
- `rules/PROJECT.md` (chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 1 sau khi toàn bộ tiêu chí nghiệm thu đã đạt)

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Docker Compose (`docker-compose.yml`)
- Service `postgres` dùng image `postgres:16-alpine`, `container_name: taskboard-postgres`.
- Map cổng `5432:5432`.
- Biến môi trường mặc định:
  - `POSTGRES_DB: taskboard`
  - `POSTGRES_USER: taskboard`
  - `POSTGRES_PASSWORD: taskboard`
- Gắn named volume `postgres_data:/var/lib/postgresql/data`.
- Khai báo `healthcheck` với `pg_isready -U taskboard -d taskboard`.

### 3.2. Khung Spring Boot (`backend/`)
- `pom.xml`:
  - Parent: `spring-boot-starter-parent` bản `3.4.x` ổn định mới nhất (ví dụ `3.4.5`).
  - `java.version`: `17`, `groupId`: `com.taskboard`, `artifactId`: `taskboard-backend`.
  - Dependencies:
    - `spring-boot-starter-web`
    - `spring-boot-starter-data-jpa`
    - `spring-boot-starter-security`
    - `spring-boot-starter-validation`
    - `org.flywaydb:flyway-core`
    - `org.flywaydb:flyway-database-postgresql` (bắt buộc cho Spring Boot 3.3+/Flyway 10+)
    - `org.postgresql:postgresql` (`scope: runtime`)
    - `org.projectlombok:lombok` (`optional: true`, cấu hình `annotationProcessorPaths` trong `maven-compiler-plugin` và exclude trong `spring-boot-maven-plugin`)
    - `spring-boot-starter-test` (`scope: test`)
- Maven Wrapper (`only-script`, không cần file `.jar` nhị phân) chạy được `./mvnw` (Linux/macOS) và `mvnw.cmd` (Windows).
- `application.yml`:
  - `server.port: ${SERVER_PORT:8080}`
  - `spring.datasource.url: ${DB_URL:jdbc:postgresql://localhost:5432/taskboard}`
  - `spring.datasource.username: ${DB_USERNAME:taskboard}`
  - `spring.datasource.password: ${DB_PASSWORD:taskboard}`
  - `spring.jpa.hibernate.ddl-auto: validate`
  - `spring.jpa.open-in-view: false`
  - `spring.flyway.enabled: true`
  - `spring.flyway.locations: classpath:db/migration`
- `TaskboardApplicationTests.java`: kiểm thử `@SpringBootTest` với `contextLoads()` để xác minh nạp Spring context, kết nối PostgreSQL, chạy Flyway và Hibernate `validate` thành công.

### 3.3. Schema Flyway (`V1__init_schema.sql`)
Tất cả khóa chính dùng `BIGSERIAL PRIMARY KEY` (tương ứng `BIGINT` / Java `Long`).

1. **`users`**
   - `id BIGSERIAL PRIMARY KEY`
   - `email VARCHAR(255) NOT NULL UNIQUE`
   - `password_hash VARCHAR(255) NOT NULL`
   - `full_name VARCHAR(100) NOT NULL`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`

2. **`boards`**
   - `id BIGSERIAL PRIMARY KEY`
   - `title VARCHAR(150) NOT NULL`
   - `description TEXT`
   - `owner_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`

3. **`board_members`**
   - `id BIGSERIAL PRIMARY KEY`
   - `board_id BIGINT NOT NULL REFERENCES boards(id) ON DELETE CASCADE`
   - `user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE`
   - `role VARCHAR(20) NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('OWNER', 'MEMBER'))`
   - `joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - `CONSTRAINT uq_board_members_board_user UNIQUE (board_id, user_id)`

4. **`lists`**
   - `id BIGSERIAL PRIMARY KEY`
   - `board_id BIGINT NOT NULL REFERENCES boards(id) ON DELETE CASCADE`
   - `title VARCHAR(150) NOT NULL`
   - `position BIGINT NOT NULL` (phục vụ cơ chế giãn cách lớn 1000, 2000, 3000)
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`

5. **`cards`**
   - `id BIGSERIAL PRIMARY KEY`
   - `list_id BIGINT NOT NULL REFERENCES lists(id) ON DELETE CASCADE`
   - `title VARCHAR(200) NOT NULL`
   - `description TEXT`
   - `position BIGINT NOT NULL` (phục vụ cơ chế giãn cách lớn 1000, 2000, 3000)
   - `assignee_id BIGINT REFERENCES users(id) ON DELETE SET NULL`
   - `due_date TIMESTAMPTZ`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`

6. **Indexes bắt buộc**
   - `idx_boards_owner_id ON boards(owner_id)`
   - `idx_board_members_user_id ON board_members(user_id)`
   - `idx_lists_board_position ON lists(board_id, position)`
   - `idx_cards_list_position ON cards(list_id, position)`
   - `idx_cards_assignee_id ON cards(assignee_id)`

### 3.4. Luồng khởi động & Trường hợp lỗi
- **Luồng chuẩn:** `docker compose up -d` khởi chạy PostgreSQL đạt `healthy` -> chạy Spring Boot -> Flyway kiểm tra bảng `flyway_schema_history` và thực thi `V1__init_schema.sql` trong transaction -> Hibernate chạy `validate` -> ứng dụng sẵn sàng tại cổng `8080`.
- **PostgreSQL chưa chạy / sai thông tin kết nối / trùng cổng `5432`:** Ứng dụng phải fail-fast khi khởi động và báo rõ lỗi kết nối; tuyệt đối không chuyển sang H2 hoặc bỏ qua DB.
- **Trùng cổng `8080`:** Dừng khởi động và báo rõ xung đột cổng; không tự ý đổi cổng mặc định trong `application.yml`.
- **Lỗi SQL hoặc lỗi Flyway (ví dụ thiếu `flyway-database-postgresql` hoặc sai cú pháp):** Flyway rollback migration và ứng dụng dừng khởi động; không tắt Flyway, không sửa `ddl-auto`.
- **Vi phạm ràng buộc dữ liệu (trùng `users.email`, trùng `(board_id, user_id)`, `role` sai giá trị, FK không tồn tại):** PostgreSQL từ chối bản ghi ở tầng DB.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **PostgreSQL chạy khỏe trên cổng `5432`:**
   - Lệnh: `docker compose up -d && docker compose ps`
   - Đạt khi: container `taskboard-postgres` ở trạng thái `Up (healthy)`, map cổng `5432`.
2. **Build và test tự động pass:**
   - Lệnh: `cd backend && ./mvnw test` (Windows: `mvnw.cmd test`)
   - Đạt khi: build thành công (`BUILD SUCCESS`), `TaskboardApplicationTests.contextLoads` pass.
3. **Ứng dụng khởi động được và Flyway áp dụng thành công V1:**
   - Lệnh: `cd backend && ./mvnw spring-boot:run`
   - Đạt khi: log có `Successfully applied 1 migration to schema "public"` (hoặc xác nhận schema đã ở version `1`) và `Started TaskboardApplication` trên cổng `8080`, không có ngoại lệ.
4. **Đủ 5 bảng lõi và bảng lịch sử Flyway trong PostgreSQL:**
   - Lệnh: `docker exec taskboard-postgres psql -U taskboard -d taskboard -c "\dt"`
   - Đạt khi: liệt kê đủ `users`, `boards`, `board_members`, `lists`, `cards`, `flyway_schema_history`.
5. **Đúng kiểu dữ liệu, cột mở rộng và ràng buộc khóa:**
   - Lệnh: `docker exec taskboard-postgres psql -U taskboard -d taskboard -c "\d users" -c "\d boards" -c "\d board_members" -c "\d lists" -c "\d cards"`
   - Đạt khi: khóa chính đều là `bigint` (`nextval`), có `board_members.role` (kèm CHECK và UNIQUE `(board_id, user_id)`), `lists.position`, `cards.position`, `cards.assignee_id` (`ON DELETE SET NULL`), `cards.due_date` và đủ 5 index.
6. **Tuân thủ phạm vi và quy tắc:**
   - Kiểm tra `git status` (hoặc liệt kê file đã tạo/sửa): không có file ngoài mục 2, `application.yml` giữ `ddl-auto: validate`, `rules/PROJECT.md` được cập nhật ngắn gọn và trình bày rõ phần đã sửa.