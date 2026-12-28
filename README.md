# Team Task Management Board (TaskBoard)

Ứng dụng web quản lý công việc nhóm theo mô hình bảng Kanban (tương tự Trello bản gọn v1), xây dựng với Spring Boot 3, PostgreSQL + Flyway, React (Vite) + Tailwind CSS + `dnd-kit` và đóng gói trọn bộ bằng Docker Compose.

## 1. Giới thiệu & Tính năng chính

- **Xác thực & bảo mật:** Đăng ký, đăng nhập bằng JWT Access Token (Stateless), mã hóa mật khẩu bằng BCrypt, xử lý lỗi tập trung theo cấu trúc JSON thống nhất.
- **Quản lý bảng, cột & thẻ Kanban:** Tạo, xem, sửa, xóa bảng (`boards`), cột (`lists`), thẻ (`cards`) kèm hộp thoại xác nhận tùy chỉnh (`ConfirmDialog`) và giao diện tải bảng không N+1 query.
- **Kéo thả mượt mà (`dnd-kit`):** Kéo thả thẻ trong cùng cột và sang cột khác (kể cả cột trống), hỗ trợ `DragOverlay`, `optimistic update` kèm tự động `rollback` khi API lỗi; cơ chế giãn cách vị trí `1000` (tự động `rebalance` khi khoảng cách `< 2`).
- **Làm việc nhóm:** Mời thành viên vào bảng theo email, phân quyền `OWNER` / `MEMBER` ngay ở tầng Service, đổi vai trò, xóa thành viên hoặc tự rời bảng (bảo vệ `OWNER` duy nhất, đồng bộ `boards.owner_id`, tự dọn `cards.assignee_id`), giao việc (`assigneeId`) và đặt hạn chót (`dueDate` phân màu quá hạn / sắp đến hạn).

## 2. Công nghệ sử dụng

- **Backend:** Java 17, Spring Boot 3.4, Spring Web, Spring Data JPA (`ddl-auto: validate`), Spring Security (JWT Stateless, `jjwt 0.12.6`), Bean Validation, Lombok.
- **Database:** PostgreSQL 16, quản lý schema bằng Flyway (`V1__init_schema.sql`).
- **Frontend:** React 19 (Vite 6, JavaScript), React Router, Axios, Tailwind CSS v4 (`@tailwindcss/vite`), `@dnd-kit/core` / `@dnd-kit/sortable` / `@dnd-kit/utilities`, `lucide-react`.
- **Triển khai:** Docker, Docker Compose (3 container: `postgres`, `backend`, `frontend`), Nginx 1.27 (SPA fallback + reverse proxy `/api/`).

## 3. Chạy nhanh toàn bộ hệ thống bằng Docker (Khuyên dùng)

**Yêu cầu:** Docker Desktop (Windows/macOS) hoặc Docker Engine + Docker Compose v2 (Linux). Không bắt buộc phải tạo file `.env` trước (mọi biến đều có giá trị mặc định để chạy local).

```bash
docker compose up --build -d
```

Kiểm tra trạng thái 3 container (`postgres` và `backend` ở trạng thái `healthy`, `frontend` ở trạng thái `Up`):

```bash
docker compose ps
```

- **Truy cập ứng dụng:** http://localhost:5173
- **API Backend (qua Nginx proxy):** http://localhost:5173/api/...
- **API Backend (trực tiếp):** http://localhost:8080

Một số lệnh quản lý hữu ích:

```bash
# Xem log toàn bộ hệ thống hoặc từng service
docker compose logs -f
docker compose logs -f backend

# Dừng container (giữ nguyên dữ liệu PostgreSQL)
docker compose down

# Dừng container và xóa luôn volume dữ liệu PostgreSQL
docker compose down -v
```

## 4. Cấu hình biến môi trường

Sao chép `.env.example` thành `.env` nếu bạn muốn tùy chỉnh cổng, thông tin DB hoặc secret JWT:

```bash
cp .env.example .env
```

Các biến chính:

| Biến | Mặc định | Ghi chú |
| --- | --- | --- |
| `POSTGRES_DB` | `taskboard` | Tên database PostgreSQL |
| `POSTGRES_USER` | `taskboard` | Tài khoản PostgreSQL |
| `POSTGRES_PASSWORD` | `taskboard` | Mật khẩu PostgreSQL |
| `POSTGRES_PORT` | `5432` | Cổng map ra máy host cho DB |
| `BACKEND_PORT` | `8080` | Cổng map ra máy host cho Backend |
| `FRONTEND_PORT` | `5173` | Cổng map ra máy host cho Frontend (Nginx) |
| `JWT_SECRET` | *(dev key)* | **Bắt buộc tối thiểu 32 ký tự** khi triển khai thực tế |
| `JWT_EXPIRATION_MS` | `86400000` | Thời hạn JWT Access Token (24 giờ) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Origin Frontend được phép gọi API trực tiếp |

> Không commit file `.env` thật vào Git (đã được thêm vào `.gitignore`).

## 5. Chạy chế độ phát triển (Local Dev)

**Yêu cầu:** Java 17, Node.js 20+, Docker.

1. **Khởi chạy riêng PostgreSQL:**
   ```bash
   docker compose up -d postgres
   ```
   *(Lưu ý trên Windows: nếu máy có cài sẵn service PostgreSQL chiếm cổng `5432`, hãy dừng service đó trước khi chạy container.)*

2. **Chạy Backend (cổng `8080`):**
   - Linux/macOS/Git Bash:
     ```bash
     cd backend && ./mvnw spring-boot:run
     ```
   - Windows PowerShell (nếu JDK mặc định không phải 17, set tạm `JAVA_HOME` trỏ tới JDK 17):
     ```powershell
     cd backend
     .\mvnw.cmd spring-boot:run
     ```

3. **Chạy Frontend (cổng `5173`):**
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
   Khi chạy local không đặt `VITE_API_BASE_URL`, Axios mặc định gọi thẳng `http://localhost:8080`.

## 6. Chạy kiểm thử & build

- **Backend (60 unit & integration tests, cần PostgreSQL đang chạy):**
  ```bash
  cd backend && ./mvnw test        # Linux/macOS/Git Bash
  cd backend && .\mvnw.cmd test    # Windows PowerShell
  ```
- **Frontend (build production):**
  ```bash
  cd frontend && npm run build
  ```

## 7. Tổng hợp API chính & Cấu trúc thư mục

### Nhóm API chính

| Nhóm | Method & Endpoint | Quyền | Mô tả |
| --- | --- | --- | --- |
| Auth | `POST /api/auth/register` | Công khai | Đăng ký tài khoản mới (`201`) |
| Auth | `POST /api/auth/login` | Công khai | Đăng nhập lấy JWT (`200`) |
| Auth | `GET /api/auth/me` | Đã đăng nhập | Thông tin tài khoản hiện tại (`200`) |
| Boards | `GET /api/boards`, `POST /api/boards` | Đã đăng nhập | Danh sách bảng của user / Tạo bảng (`OWNER`) |
| Boards | `GET /api/boards/{boardId}`, `PUT /api/boards/{boardId}` | Thành viên | Xem / Cập nhật bảng |
| Boards | `DELETE /api/boards/{boardId}` | `OWNER` | Xóa bảng (`204`) |
| Members | `GET /api/boards/{boardId}/members` | Thành viên | Danh sách thành viên (`OWNER` đứng đầu) |
| Members | `POST /api/boards/{boardId}/members` | `OWNER` | Mời thành viên theo `email` |
| Members | `PATCH /api/boards/{boardId}/members/{userId}` | `OWNER` | Đổi vai trò `OWNER` / `MEMBER` |
| Members | `DELETE /api/boards/{boardId}/members/{userId}` | `OWNER` hoặc chính mình | Xóa thành viên / Tự rời bảng (tự dọn `assigneeId`) |
| Lists | `GET /api/boards/{boardId}/lists`, `POST /api/boards/{boardId}/lists` | Thành viên | Tải toàn bộ cột + thẻ / Tạo cột mới |
| Lists | `PUT /api/lists/{listId}`, `DELETE /api/lists/{listId}` | Thành viên | Đổi tên / Xóa cột (xóa dây chuyền thẻ con) |
| Cards | `POST /api/lists/{listId}/cards` | Thành viên | Tạo thẻ (hỗ trợ `assigneeId`, `dueDate`) |
| Cards | `GET /api/cards/{cardId}`, `PUT /api/cards/{cardId}`, `DELETE /api/cards/{cardId}` | Thành viên | Xem / Cập nhật (`assigneeId`, `dueDate`) / Xóa thẻ |
| Cards | `PATCH /api/cards/{cardId}/move` | Thành viên | Di chuyển thẻ trong cùng cột hoặc sang cột khác cùng bảng |

### Cấu trúc thư mục

```text
Co-work-Management/
├── docker-compose.yml       # Orchestration 3 service: postgres, backend, frontend
├── .env.example             # Mẫu biến môi trường
├── .gitignore
├── README.md
├── backend/                 # Spring Boot 3.4 (Java 17, Maven Wrapper, Flyway)
│   ├── Dockerfile
│   ├── .dockerignore
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/taskboard/
│       │   ├── auth/        # Đăng ký, đăng nhập, /me
│       │   ├── board/       # Boards, BoardMembers, BoardAccessService
│       │   ├── list/        # BoardList (cột Kanban)
│       │   ├── card/        # Card CRUD & moveCard
│       │   ├── security/    # Spring Security, JWT, CORS
│       │   ├── user/        # User entity & repository
│       │   └── common/      # ErrorResponse & GlobalExceptionHandler
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/V1__init_schema.sql
│       └── test/java/com/taskboard/   # 60 unit & integration tests
└── frontend/                # React 19 (Vite, Tailwind CSS v4, dnd-kit)
    ├── Dockerfile
    ├── .dockerignore
    ├── nginx.conf           # SPA fallback & reverse proxy /api/
    ├── package.json
    └── src/
        ├── api/             # Axios client & các module API
        ├── context/         # AuthContext
        ├── components/      # Navbar, ConfirmDialog, ListColumn, SortableCard, CardItem, CardModal, BoardMembersModal
        ├── pages/           # LoginPage, RegisterPage, BoardsPage, BoardDetailPage
        └── utils/           # kanbanDnd.js, cardMeta.js
```
