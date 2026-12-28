# Team Task Management Board

## Mục tiêu
Web giúp nhóm nhỏ theo dõi công việc theo bảng Kanban.

## Tính năng v1
- Đăng ký, đăng nhập
- Tạo, sửa, xóa bảng, cột, thẻ
- Kéo thả thẻ
- Chưa có: mời thành viên, bình luận, thông báo

## Quan hệ dữ liệu
- users và boards: nhiều-nhiều qua board_members
- board có nhiều lists
- list có nhiều cards

## Cấu trúc và lệnh
- backend/  : chạy ./mvnw spring-boot:run, test ./mvnw test
- frontend/ : chạy npm run dev
- database  : docker compose up -d

## Trạng thái
- **Mốc 1 (Hoàn thành - 2026-12-27):** Khởi tạo khung Spring Boot 3.4.5 (Java 17, `mvnw`/`mvnw.cmd` only-script), Docker Compose PostgreSQL 16 (`taskboard-postgres:5432`), Flyway `V1__init_schema.sql` (5 bảng lõi `users`, `boards`, `board_members`, `lists`, `cards` và 5 index), giữ `ddl-auto: validate`. `./mvnw test`, khởi chạy cổng `8080` và kiểm tra schema PostgreSQL đều đạt.
- **Mốc 2 (Hoàn thành - 2026-12-27):** Thêm `User`/`UserRepository`, xử lý lỗi tập trung (`ErrorResponse`, `GlobalExceptionHandler`), Spring Security Stateless + JWT (`jjwt 0.12.6`, BCrypt, CORS `http://localhost:5173`), 3 API `/api/auth/register`, `/api/auth/login`, `/api/auth/me` (DTO Java `record`). 19/19 test (`TaskboardApplicationTests`, `JwtServiceTest`, `AuthIntegrationTest`) và toàn bộ kiểm tra `curl` + PostgreSQL đều đạt.
- **Mốc 3A (Hoàn thành - 2026-12-27):** Thêm `Board`/`BoardMember`/`BoardRole`, `BoardAccessService` (`requireMember`/`requireOwner`), 5 API CRUD `/api/boards`, bổ sung xử lý lỗi `400`/`403`/`404` vào `GlobalExceptionHandler`. 28/28 test (19 test cũ + 9 test `BoardIntegrationTest`), Hibernate `validate` và kiểm tra cô lập quyền 2 tài khoản bằng `curl` đều đạt.
- **Mốc 3B (Hoàn thành - 2026-12-28):** Thêm `BoardList`/`Card`, 8 API CRUD cột & thẻ (tải toàn bộ bảng Kanban không N+1 query, gán `position` bước nhảy `1000`, `saveAndFlush` cho `PUT`, kiểm tra quyền qua `BoardAccessService.requireMember`). 43/43 test (28 test cũ + 8 `BoardListIntegrationTest` + 7 `CardIntegrationTest`), Hibernate `validate` và kịch bản `curl` 2 tài khoản đều đạt.
- **Mốc 3C (Hoàn thành - 2026-12-28):** Thêm `PATCH /api/cards/{cardId}/move` (`MoveCardRequest`, `BadRequestException`, `CardService.moveCard` chạy trong 1 `@Transactional`, tính vị trí khoảng cách lớn `1000` + tự động `rebalance` khi khoảng cách `< 2`, chặn chéo bảng `403`/`400`). 52/52 test (43 test cũ + 9 `CardMoveIntegrationTest`) và kiểm tra thực tế bằng `curl` đều đạt.
- **Mốc 4A (Hoàn thành - 2026-12-28):** Khởi tạo `frontend/` bằng React (Vite) + JavaScript + Tailwind CSS v4 (`@tailwindcss/vite`) + `lucide-react` trên cổng `5173`, lớp API tập trung `src/api/` (Axios interceptor gắn JWT + xử lý `401`), `AuthContext`, `ConfirmDialog` và 4 màn hình `/login`, `/register`, `/boards`, `/boards/:boardId` kết nối thật với Backend `8080`. `npm run build` pass, `52/52` backend test pass và toàn bộ 8/8 kịch bản E2E trên trình duyệt đều đạt.
- **Mốc 4B (Hoàn thành - 2026-12-28):** Tích hợp `@dnd-kit/core`, `@dnd-kit/sortable`, `@dnd-kit/utilities` kéo thả thẻ Kanban (`utils/kanbanDnd.js` tiền tố `list-`/`card-`, `SortableCard.jsx` tách khỏi `CardItem.jsx`, `DragOverlay`, optimistic update + rollback qua `dragSnapshotRef` khi `PATCH /api/cards/{cardId}/move` lỗi). `npm run build` pass, `52/52` backend test pass và đủ 6/6 kịch bản kéo thả + rollback E2E trên trình duyệt đều đạt.
- **Mốc 5A (Hoàn thành - 2026-12-28):** Thêm bộ API quản lý thành viên bảng (`/api/boards/{boardId}/members` — mời theo email, đổi vai trò `OWNER`/`MEMBER`, xóa/tự rời bảng kèm bảo vệ `OWNER` duy nhất, đồng bộ `boards.owner_id` và tự dọn `cards.assignee_id = null`) và mở rộng `CreateCardRequest`/`UpdateCardRequest` hỗ trợ `assigneeId` (kiểm tra thành viên bảng) & `dueDate`. 60/60 test (52 test cũ + 6 `BoardMemberIntegrationTest` + 2 `CardIntegrationTest`), Hibernate `validate` và kịch bản `curl` 2 tài khoản đều đạt.
- **Mốc 5B (Hoàn thành - 2026-12-28):** Hoàn thiện giao diện làm việc nhóm trên `frontend/` (`memberApi.js`, `utils/cardMeta.js`, `BoardMembersModal.jsx`, mở rộng `BoardDetailPage`/`ListColumn`/`SortableCard`/`CardItem`/`CardModal` hỗ trợ mời thành viên, đổi vai trò, xóa/tự rời bảng qua `ConfirmDialog`, gán/gỡ người phụ trách & hạn chót phân màu quá hạn/sắp đến hạn, giữ nguyên `dnd-kit` và `GripVertical`). `npm run build` pass, `60/60` backend test pass và đủ 7/7 kịch bản E2E 2 tài khoản trên trình duyệt đều đạt.
- **Mốc 5C (Hoàn thành - 2026-12-28 — Hoàn tất bản v1):** Đóng gói full-stack bằng Docker (`backend/Dockerfile` multi-stage non-root, `frontend/Dockerfile` + `nginx.conf` SPA fallback & reverse proxy `/api/`, `.dockerignore`, mở rộng `docker-compose.yml` 3 service kèm `healthcheck` và giá trị mặc định, `.env.example`, `.gitignore`, `README.md`, sửa `??` trong `frontend/src/api/client.js`). Cả 3 container khởi chạy khỏe (`postgres`/`backend` healthy, `frontend` cổng `5173`), kiểm tra `curl` + E2E Docker + `60/60` test Backend + `npm run build` Frontend đều đạt.