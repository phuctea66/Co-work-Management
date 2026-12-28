# SPEC3A: Mốc 3A — CRUD Bảng (`boards`), Thành viên bảng (`board_members`) & Phân quyền Service

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Tạo Entity và Repository cho `boards` và `board_members` khớp chính xác `V1__init_schema.sql` (giữ nguyên `spring.jpa.hibernate.ddl-auto=validate`).
- Bổ sung xử lý lỗi `403 Forbidden`, `404 Not Found` và `400 Bad Request` (sai kiểu tham số URL) vào `GlobalExceptionHandler` theo đúng chuẩn `ErrorResponse`.
- Xây dựng `BoardAccessService` dùng chung để kiểm tra quyền thành viên bảng ở tầng Service (tái sử dụng cho Mốc 3B `List`/`Card` và Mốc 5).
- Triển khai 5 API CRUD cho `Board`:
  - `POST /api/boards` — tạo bảng mới và tự động gán người tạo làm `OWNER` trong `board_members`.
  - `GET /api/boards` — lấy danh sách các bảng mà người dùng hiện tại là thành viên.
  - `GET /api/boards/{boardId}` — xem chi tiết bảng (chỉ thành viên).
  - `PUT /api/boards/{boardId}` — cập nhật tiêu đề/mô tả bảng (chỉ thành viên).
  - `DELETE /api/boards/{boardId}` — xóa bảng (chỉ `OWNER`).
- Viết integration test kiểm chứng đầy đủ CRUD, cô lập dữ liệu giữa 2 tài khoản và phân quyền `OWNER` / `MEMBER` / người ngoài bảng.

### KHÔNG làm trong mốc này
- KHÔNG tạo Entity/Repository/Service/Controller cho `lists` và `cards` (để sang Mốc 3B).
- KHÔNG làm API mời/xóa thành viên hay đổi vai trò thành viên bảng (để sang Mốc 5).
- KHÔNG tạo file migration Flyway mới và KHÔNG sửa `V1__init_schema.sql`.
- KHÔNG sửa code trong package `auth/`, `user/` hay `security/`.
- KHÔNG tạo bất kỳ file nào trong `frontend/`.
- KHÔNG dùng `@Data` trên Entity, KHÔNG dùng `@Autowired` trên field, KHÔNG trả Entity trực tiếp ra API.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Chỉnh sửa
- `backend/src/main/java/com/taskboard/common/exception/GlobalExceptionHandler.java`
- `.agent/rules/PROJECT.md` (chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 3A sau khi toàn bộ tiêu chí nghiệm thu đạt)

### Tạo mới
- `backend/src/main/java/com/taskboard/common/exception/ResourceNotFoundException.java`
- `backend/src/main/java/com/taskboard/common/exception/ForbiddenException.java`
- `backend/src/main/java/com/taskboard/board/BoardRole.java`
- `backend/src/main/java/com/taskboard/board/Board.java`
- `backend/src/main/java/com/taskboard/board/BoardMember.java`
- `backend/src/main/java/com/taskboard/board/BoardRepository.java`
- `backend/src/main/java/com/taskboard/board/BoardMemberRepository.java`
- `backend/src/main/java/com/taskboard/board/BoardAccessService.java`
- `backend/src/main/java/com/taskboard/board/BoardService.java`
- `backend/src/main/java/com/taskboard/board/BoardController.java`
- `backend/src/main/java/com/taskboard/board/dto/CreateBoardRequest.java`
- `backend/src/main/java/com/taskboard/board/dto/UpdateBoardRequest.java`
- `backend/src/main/java/com/taskboard/board/dto/BoardResponse.java`
- `backend/src/test/java/com/taskboard/board/BoardIntegrationTest.java`

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Xử lý lỗi bổ sung (`common/exception/`)
- Tạo `ResourceNotFoundException` và `ForbiddenException` (kế thừa `RuntimeException`).
- Bổ sung vào `GlobalExceptionHandler`:
  - `ResourceNotFoundException` -> `404 Not Found`.
  - `ForbiddenException` và `org.springframework.security.access.AccessDeniedException` -> `403 Forbidden`.
  - `MethodArgumentTypeMismatchException` -> `400 Bad Request` (ví dụ gọi `/api/boards/abc`).
- Mọi phản hồi lỗi đều giữ nguyên cấu trúc `ErrorResponse`: `{ "timestamp", "status", "error", "message", "fieldErrors" }`.

### 3.2. Entity & Repository (`board/`)
- `BoardRole`: enum gồm `OWNER`, `MEMBER`.
- `Board.java`:
  - `@Entity`, `@Table(name = "boards")`, `@Getter`, `@Setter`, `@NoArgsConstructor` (không dùng `@Data`).
  - Các trường khớp `V1__init_schema.sql`:
    - `id` (`Long`, `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`)
    - `title` (`String`, `nullable = false`, `length = 150`)
    - `description` (`String`, `@Column(columnDefinition = "text")` — bắt buộc khớp kiểu `TEXT` của PostgreSQL khi chạy `ddl-auto: validate`)
    - `owner` (`User`, `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "owner_id", nullable = false)`)
    - `createdAt` (`Instant`, `@Column(name = "created_at", nullable = false, updatable = false)`)
    - `updatedAt` (`Instant`, `@Column(name = "updated_at", nullable = false)`)
  - Dùng `@PrePersist` / `@PreUpdate` để tự gán `createdAt`, `updatedAt` bằng `Instant.now()`.
- `BoardMember.java`:
  - `@Entity`, `@Table(name = "board_members", uniqueConstraints = @UniqueConstraint(name = "uq_board_members_board_user", columnNames = {"board_id", "user_id"}))`, `@Getter`, `@Setter`, `@NoArgsConstructor`.
  - Các trường khớp `V1__init_schema.sql`:
    - `id` (`Long`, `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`)
    - `board` (`Board`, `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "board_id", nullable = false)`)
    - `user` (`User`, `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "user_id", nullable = false)`)
    - `role` (`BoardRole`, `@Enumerated(EnumType.STRING)`, `@Column(nullable = false, length = 20)`)
    - `joinedAt` (`Instant`, `@Column(name = "joined_at", nullable = false, updatable = false)`)
  - Dùng `@PrePersist` để tự gán `joinedAt` bằng `Instant.now()` và mặc định `role = BoardRole.MEMBER` nếu null.
- `BoardRepository`: kế thừa `JpaRepository<Board, Long>`.
- `BoardMemberRepository`: kế thừa `JpaRepository<BoardMember, Long>`, gồm:
  - `Optional<BoardMember> findByBoardIdAndUserId(Long boardId, Long userId)`
  - `@Query("SELECT bm FROM BoardMember bm JOIN FETCH bm.board b WHERE bm.user.id = :userId ORDER BY b.createdAt DESC, b.id DESC") List<BoardMember> findAllByUserIdWithBoard(@Param("userId") Long userId)` (tránh N+1 query và `LazyInitializationException` khi `open-in-view: false`)
  - `void deleteByBoardId(Long boardId)`

### 3.3. Kiểm tra quyền ở tầng Service (`BoardAccessService`)
- Cung cấp 2 hàm dùng chung (constructor injection):
  - `BoardMember requireMember(Long boardId, Long userId)`: kiểm tra `boardRepository.existsById(boardId)` — không tồn tại ném `ResourceNotFoundException("Không tìm thấy bảng")`; sau đó gọi `boardMemberRepository.findByBoardIdAndUserId(boardId, userId)` — không tìm thấy ném `ForbiddenException("Bạn không có quyền truy cập bảng này")`.
  - `BoardMember requireOwner(Long boardId, Long userId)`: gọi `requireMember(boardId, userId)`; nếu `member.getRole() != BoardRole.OWNER` ném `ForbiddenException("Chỉ chủ sở hữu mới có quyền thực hiện thao tác này")`.

### 3.4. DTO, Service & Controller (`board/`)
- Toàn bộ DTO dùng Java `record`:
  - `CreateBoardRequest`:
    - `@NotBlank(message = "Tiêu đề bảng không được để trống") @Size(max = 150, message = "Tiêu đề bảng không được vượt quá 150 ký tự") String title`
    - `@Size(max = 5000, message = "Mô tả bảng không được vượt quá 5000 ký tự") String description` (tùy chọn, cho phép null)
    - Compact constructor: trim `title` nếu khác null; trim `description` nếu khác null (nếu rỗng sau khi trim thì chuẩn hóa thành `null`).
  - `UpdateBoardRequest`: cùng trường, ràng buộc validation và compact constructor trim như `CreateBoardRequest`.
  - `BoardResponse`: `Long id`, `String title`, `String description`, `Long ownerId`, `BoardRole myRole`, `Instant createdAt`, `Instant updatedAt`.
- Luồng xử lý `BoardService` (dùng `@RequiredArgsConstructor`):
  - **Tạo bảng (`createBoard`, `@Transactional`):** lấy reference/entity `User` theo `userId` (không thấy ném `UnauthorizedException`), lưu `Board` mới, đồng thời tạo và lưu `BoardMember` với `role = BoardRole.OWNER` trong cùng transaction. Trả `BoardResponse`.
  - **Danh sách bảng (`getMyBoards`, `@Transactional(readOnly = true)`):** gọi `boardMemberRepository.findAllByUserIdWithBoard(userId)`, map sang `List<BoardResponse>` ngay trong transaction.
  - **Xem chi tiết (`getBoardById`, `@Transactional(readOnly = true)`):** gọi `boardAccessService.requireMember(boardId, userId)`, trả `BoardResponse`.
  - **Cập nhật (`updateBoard`, `@Transactional`):** gọi `boardAccessService.requireMember(boardId, userId)`, cập nhật `title` và `description` của `Board`, lưu và trả `BoardResponse`.
  - **Xóa (`deleteBoard`, `@Transactional`):** gọi `boardAccessService.requireOwner(boardId, userId)`, xóa `boardMemberRepository.deleteByBoardId(boardId)` và `boardMemberRepository.flush()` trước khi gọi `boardRepository.delete(board)` để tránh xung đột Persistence Context trong cùng transaction (đặc biệt khi chạy `@Transactional` test).
- `BoardController` (`/api/boards`):
  - Lấy `userId` từ `@AuthenticationPrincipal CustomUserDetails principal`.
  - `POST /api/boards` -> `201 Created` + `BoardResponse`.
  - `GET /api/boards` -> `200 OK` + `List<BoardResponse>`.
  - `GET /api/boards/{boardId}` -> `200 OK` + `BoardResponse`.
  - `PUT /api/boards/{boardId}` -> `200 OK` + `BoardResponse`.
  - `DELETE /api/boards/{boardId}` -> `204 No Content`.

### 3.5. Trường hợp lỗi bắt buộc xử lý đúng
- **Chưa đăng nhập gọi bất kỳ API `/api/boards/**` nào:** trả `401 Unauthorized` đúng định dạng `ErrorResponse`.
- **Dữ liệu đầu vào sai (`title` rỗng, chỉ chứa khoảng trắng `"   "`, hoặc > 150 ký tự):** trả `400 Bad Request` kèm `fieldErrors.title`.
- **Sai kiểu `boardId` (ví dụ `GET /api/boards/abc`):** trả `400 Bad Request` đúng định dạng `ErrorResponse`.
- **Bảng không tồn tại (`boardId = 999999`):** trả `404 Not Found` đúng định dạng `ErrorResponse`.
- **Người ngoài bảng gọi `GET`/`PUT`/`DELETE /api/boards/{boardId}`:** trả `403 Forbidden`, không lộ dữ liệu bảng và không làm thay đổi DB.
- **Thành viên vai trò `MEMBER` gọi `DELETE /api/boards/{boardId}`:** trả `403 Forbidden`; nhưng gọi `GET` và `PUT` vẫn thành công (`200 OK`).
- **Tạo bảng thất bại giữa chừng:** transaction rollback toàn bộ, không để lại `boards` mồ côi thiếu bản ghi `OWNER` trong `board_members`.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Build và toàn bộ test tự động pass (giữ nguyên toàn bộ test Mốc 1 & Mốc 2):**
   - Lệnh: `docker compose up -d && cd backend && ./mvnw test` (Windows: `mvnw.cmd test`)
   - Đạt khi: `BUILD SUCCESS`, pass 19 test cũ và toàn bộ test mới trong `BoardIntegrationTest` (gồm: 401 khi chưa login; tạo/xem/sửa/xóa bảng; danh sách bảng chỉ trả bảng của user hiện tại; validate raw JSON `"title": "   "` trả 400; `boardId` sai kiểu trả 400; bảng không tồn tại trả 404; user B không xem/sửa/xóa được bảng của user A -> 403; user có vai trò `MEMBER` xem/sửa được -> 200 nhưng xóa bị chặn -> 403; xóa bảng thành công -> 204 và `board_members` được dọn sạch).
2. **Kiểm tra khởi động app & Hibernate `validate` với 2 Entity mới:**
   - Lệnh: `cd backend && ./mvnw spring-boot:run`
   - Đạt khi: khởi động thành công trên cổng `8080`, không có lỗi schema validation đối với bảng `boards` (cột `description TEXT`) và `board_members`.
3. **Kiểm tra thực tế cô lập quyền giữa 2 tài khoản bằng `curl`:**
   - Đăng ký 2 tài khoản `userA` và `userB`, lấy 2 JWT token.
   - `userA` tạo bảng (`POST /api/boards`) -> `201 Created`, `myRole: "OWNER"`.
   - `userB` gọi `GET /api/boards` -> danh sách rỗng `[]`.
   - `userB` gọi `GET`, `PUT`, `DELETE /api/boards/{id}` của `userA` -> cả 3 đều trả `403 Forbidden` đúng JSON `ErrorResponse`.
   - `userA` gọi `PUT /api/boards/{id}` -> `200 OK` cập nhật đúng `title`/`description`; sau đó gọi `DELETE /api/boards/{id}` -> `204 No Content`; gọi lại `GET /api/boards/{id}` -> `404 Not Found`.
4. **Dọn dữ liệu test thủ công & kiểm tra phạm vi:**
   - Xóa tài khoản test thủ công (nếu đã tạo ngoài test tự động) khỏi PostgreSQL.
   - Kiểm tra `git status`: không có file nào tạo/sửa ngoài mục 2, `ddl-auto` giữ `validate`, `V1__init_schema.sql` không bị sửa, `.agent/rules/PROJECT.md` được cập nhật ngắn gọn trạng thái Mốc 3A.
