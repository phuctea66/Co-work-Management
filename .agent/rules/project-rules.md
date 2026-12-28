# Project Rules: Team Task Management Board

## 1. Tech Stack & Môi trường
- **Backend:** Java 17, Spring Boot 3.x, Spring Web, Spring Data JPA, Spring Security, Bean Validation (`jakarta.validation`).
- **Database:** PostgreSQL chạy qua Docker (`docker-compose.yml`), quản lý schema bắt buộc bằng **Flyway**.
- **Frontend:** React (Vite) + JavaScript + Tailwind CSS + `dnd-kit` cho kéo thả Kanban.
- **Công cụ:** Maven, Docker, JUnit 5 + Mockito / Spring Boot Test.
- **Package gốc:** com.taskboard
- DTO dùng Java record.
- Được dùng Lombok (@Getter, @Setter, @RequiredArgsConstructor); không dùng @Data trên Entity.

## 2. Kiến trúc Backend (Spring Boot)
- Tách lớp nghiêm ngặt: `Controller` -> `Service` -> `Repository`.
- **Controller** chỉ nhận request, validate đầu vào (`@Valid`), gọi Service và trả response. Tuyệt đối không viết logic nghiệp vụ hay gọi Repository trực tiếp trong Controller.
- **Không bao giờ trả JPA Entity trực tiếp ra API.** Luôn dùng Request DTO và Response DTO riêng biệt.
- Mọi lỗi nghiệp vụ, lỗi validate và lỗi bảo mật phải được xử lý tập trung tại `@RestControllerAdvice` theo cấu trúc JSON thống nhất:
  `{ "timestamp", "status", "error", "message", "fieldErrors" }`.
- Dùng constructor injection; không dùng `@Autowired` trên field.

## 3. Cơ sở dữ liệu & Flyway
- Luôn cấu hình `spring.jpa.hibernate.ddl-auto=validate`. **Tuyệt đối không đổi sang `update`, `create`, hay `create-drop`.**
- Mọi thay đổi bảng/cột/index phải thực hiện qua file migration trong `src/main/resources/db/migration/` theo định dạng `V{số}__{mo_ta_ngan}.sql`.
- **Không bao giờ chỉnh sửa file migration đã được tạo và chạy trước đó**; luôn tạo file version mới nếu cần sửa schema.
- 5 bảng lõi của bản v1: `users`, `boards`, `board_members`, `lists`, `cards`.

## 4. Bảo mật & Phân quyền
- Mã hóa mật khẩu bằng `BCryptPasswordEncoder`. Không bao giờ log hoặc trả `passwordHash` trong response.
- Xác thực Stateless bằng **JWT Access Token** (`SessionCreationPolicy.STATELESS`). Bản v1 chưa làm Refresh Token, quên mật khẩu hay OAuth2.
- Cấu hình CORS rõ ràng cho địa chỉ frontend (mặc định `http://localhost:5173`), không mở wildcard `*` kèm credentials.
- **Kiểm tra quyền ở tầng Service:** Mọi thao tác đọc/tạo/sửa/xóa trên `Board`, `List`, `Card` đều phải xác minh người dùng hiện tại là thành viên trong `board_members` (và đúng vai trò khi phân quyền ở mốc sau). Không kiểm tra quyền chỉ ở frontend.

## 5. Logic Di chuyển thẻ (Drag & Drop)
- Vị trí thẻ (`position`) dùng cơ chế khoảng cách lớn (ví dụ: `1000, 2000, 3000`, chèn giữa hai thẻ lấy trung bình cộng; chỉ sắp xếp lại toàn bộ cột khi khoảng cách `< 2`) để tránh `UPDATE` hàng loạt dòng mỗi lần kéo thả.
- API di chuyển thẻ (đổi vị trí trong cùng cột hoặc chuyển sang cột khác) bắt buộc chạy trong một `@Transactional` duy nhất và kiểm tra cả cột nguồn lẫn cột đích thuộc cùng một board mà user có quyền truy cập.

## 6. Frontend (React & dnd-kit)
- Tách toàn bộ lời gọi API vào thư mục `src/api/` dùng chung một HTTP client có interceptor tự gắn `Authorization: Bearer <token>` và xử lý khi nhận mã `401`.
- Giữ component gọn, tách riêng logic kéo thả khỏi phần hiển thị thẻ.
- Khi kéo thẻ, nếu dùng optimistic update phải có cơ chế hoàn tác (rollback) về trạng thái cũ khi API trả lỗi.

## 7. Kiểm thử & Phạm vi bản v1
- Viết test song song theo từng mốc cho các luồng quan trọng: đăng ký/đăng nhập, kiểm tra quyền thành viên bảng (user ngoài bảng phải bị chặn), và logic di chuyển thẻ.
- **Giới hạn phạm vi (Scope):** Không tự ý thêm WebSocket, gửi email, upload file, dark mode hay các tính năng ngoài yêu cầu hiện tại.

## 8. Quy trình làm việc của Agent
- **Lập kế hoạch trước khi sửa code:** Với mỗi tính năng mới hoặc phần nhạy cảm (Spring Security, Flyway migration, thuật toán đổi vị trí thẻ, cấu hình `dnd-kit`), luôn liệt kê ngắn gọn các file sẽ tạo/sửa và luồng xử lý, chờ xác nhận rồi mới thực thi.
- **Làm gọn theo từng mốc:** Chỉ thay đổi các file liên quan trực tiếp đến tác vụ hiện tại; không tự ý refactor code đang chạy ổn ở module khác.
- **Kiểm chứng sau khi sửa:** Chạy lệnh build hoặc test tương ứng sau khi chỉnh sửa code và báo rõ kết quả thành công/thất bại.
- **Sau khi hoàn thành tính năng:** Sau khi hoàn thành và kiểm tra một tính năng, cập nhật PROJECT.md (ngắn gọn) và cho tôi xem phần đã sửa.
