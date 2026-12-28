# SPEC3B: Mốc 3B — CRUD Cột (`lists`), Thẻ (`cards`) & Tải toàn bộ bảng Kanban

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Tạo Entity và Repository cho `BoardList` (bảng `lists`) và `Card` (bảng `cards`) khớp chính xác `V1__init_schema.sql`, giữ nguyên `spring.jpa.hibernate.ddl-auto=validate`.
- Tự động gán `position` theo bước nhảy `1000` (`1000, 2000, 3000...`) khi tạo cột và thẻ mới để tương thích sẵn với cơ chế kéo thả ở Mốc 3C.
- Triển khai 8 API CRUD lõi (kiểm tra quyền thành viên bảng ở tầng Service qua `BoardAccessService.requireMember`):
  - `GET /api/boards/{boardId}/lists` — lấy toàn bộ cột của bảng kèm danh sách thẻ bên trong (sắp xếp theo `position ASC, id ASC`, không N+1 query).
  - `POST /api/boards/{boardId}/lists` — tạo cột mới ở cuối bảng.
  - `PUT /api/lists/{listId}` — đổi tiêu đề cột.
  - `DELETE /api/lists/{listId}` — xóa cột và toàn bộ thẻ trong cột.
  - `POST /api/lists/{listId}/cards` — tạo thẻ mới ở cuối cột.
  - `GET /api/cards/{cardId}` — xem chi tiết thẻ.
  - `PUT /api/cards/{cardId}` — cập nhật tiêu đề, mô tả thẻ.
  - `DELETE /api/cards/{cardId}` — xóa thẻ.
- Viết integration test đầy đủ cho CRUD, thứ tự `position`, chặn truy cập chéo bảng (`403`), trường hợp `400`/`401`/`404` và xóa dây chuyền (`ON DELETE CASCADE`).

### KHÔNG làm trong mốc này
- KHÔNG làm API di chuyển thẻ / đổi vị trí thẻ hoặc đổi vị trí cột (để sang Mốc 3C).
- KHÔNG mở API gán `assigneeId` hoặc `dueDate` cho thẻ (để sang Mốc 5; Entity `Card` vẫn map 2 cột này để khớp `ddl-auto=validate` và trả `null` trong `CardResponse`).
- KHÔNG tạo file migration Flyway mới và KHÔNG sửa `V1__init_schema.sql`.
- KHÔNG sửa code trong `auth/`, `user/`, `security/`, `board/` hay `common/exception/`.
- KHÔNG tạo bất kỳ file nào trong `frontend/`.
- KHÔNG đặt tên class Entity là `List` (tránh trùng `java.util.List`); KHÔNG dùng `@Data` trên Entity; KHÔNG dùng `@Autowired` trên field; KHÔNG trả Entity trực tiếp ra API.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Tạo mới
- `backend/src/main/java/com/taskboard/list/BoardList.java`
- `backend/src/main/java/com/taskboard/list/BoardListRepository.java`
- `backend/src/main/java/com/taskboard/list/BoardListService.java`
- `backend/src/main/java/com/taskboard/list/BoardListController.java`
- `backend/src/main/java/com/taskboard/list/dto/CreateListRequest.java`
- `backend/src/main/java/com/taskboard/list/dto/UpdateListRequest.java`
- `backend/src/main/java/com/taskboard/list/dto/ListResponse.java`
- `backend/src/main/java/com/taskboard/list/dto/ListWithCardsResponse.java`
- `backend/src/main/java/com/taskboard/card/Card.java`
- `backend/src/main/java/com/taskboard/card/CardRepository.java`
- `backend/src/main/java/com/taskboard/card/CardService.java`
- `backend/src/main/java/com/taskboard/card/CardController.java`
- `backend/src/main/java/com/taskboard/card/dto/CreateCardRequest.java`
- `backend/src/main/java/com/taskboard/card/dto/UpdateCardRequest.java`
- `backend/src/main/java/com/taskboard/card/dto/CardResponse.java`
- `backend/src/test/java/com/taskboard/list/BoardListIntegrationTest.java`
- `backend/src/test/java/com/taskboard/card/CardIntegrationTest.java`

### Chỉnh sửa
- `.agent/rules/PROJECT.md` (chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 3B sau khi toàn bộ tiêu chí nghiệm thu đạt)

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Entity & Repository (`list/` và `card/`)
- **`BoardList.java`** (`@Entity`, `@Table(name = "lists")`, `@Getter`, `@Setter`, `@NoArgsConstructor`):
  - `id` (`Long`, `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`)
  - `board` (`Board`, `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "board_id", nullable = false)`)
  - `title` (`String`, `@Column(nullable = false, length = 150)`)
  - `position` (`Long`, `@Column(nullable = false)`)
  - `createdAt` (`Instant`, `@Column(name = "created_at", nullable = false, updatable = false)`)
  - `updatedAt` (`Instant`, `@Column(name = "updated_at", nullable = false)`)
  - `@PrePersist` / `@PreUpdate` tự gán `createdAt`, `updatedAt` bằng `Instant.now()`.
- **`Card.java`** (`@Entity`, `@Table(name = "cards")`, `@Getter`, `@Setter`, `@NoArgsConstructor`):
  - `id` (`Long`, `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`)
  - `list` (`BoardList`, `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "list_id", nullable = false)`)
  - `title` (`String`, `@Column(nullable = false, length = 200)`)
  - `description` (`String`, `@Column(columnDefinition = "text")` — khớp kiểu `TEXT` PostgreSQL khi chạy `ddl-auto: validate`)
  - `position` (`Long`, `@Column(nullable = false)`)
  - `assignee` (`User`, `@ManyToOne(fetch = FetchType.LAZY)`, `@JoinColumn(name = "assignee_id")` — cho phép `null`)
  - `dueDate` (`Instant`, `@Column(name = "due_date")` — cho phép `null`)
  - `createdAt` (`Instant`, `@Column(name = "created_at", nullable = false, updatable = false)`)
  - `updatedAt` (`Instant`, `@Column(name = "updated_at", nullable = false)`)
  - `@PrePersist` / `@PreUpdate` tự gán `createdAt`, `updatedAt` bằng `Instant.now()`.
- **`BoardListRepository`**:
  - `List<BoardList> findAllByBoardIdOrderByPositionAscIdAsc(Long boardId)`
  - `@Query("SELECT COALESCE(MAX(l.position), 0) FROM BoardList l WHERE l.board.id = :boardId") long findMaxPositionByBoardId(@Param("boardId") Long boardId)`
  - `@Query("SELECT l FROM BoardList l JOIN FETCH l.board WHERE l.id = :listId") Optional<BoardList> findByIdWithBoard(@Param("listId") Long listId)`
- **`CardRepository`**:
  - `List<Card> findAllByListIdInOrderByPositionAscIdAsc(Collection<Long> listIds)`
  - `@Query("SELECT COALESCE(MAX(c.position), 0) FROM Card c WHERE c.list.id = :listId") long findMaxPositionByListId(@Param("listId") Long listId)`
  - `@Query("SELECT c FROM Card c JOIN FETCH c.list l JOIN FETCH l.board WHERE c.id = :cardId") Optional<Card> findByIdWithListAndBoard(@Param("cardId") Long cardId)`
  - `void deleteByListId(Long listId)`

### 3.2. DTO (Java `record`, trim trước khi validate)
- **`CreateListRequest` / `UpdateListRequest`**:
  - `@NotBlank(message = "Tiêu đề cột không được để trống") @Size(max = 150, message = "Tiêu đề cột không được vượt quá 150 ký tự") String title`
  - Compact constructor: trim `title` khi khác `null`.
- **`ListResponse`**: `Long id`, `Long boardId`, `String title`, `Long position`, `Instant createdAt`, `Instant updatedAt`.
- **`ListWithCardsResponse`**: `Long id`, `Long boardId`, `String title`, `Long position`, `Instant createdAt`, `Instant updatedAt`, `List<CardResponse> cards`.
- **`CreateCardRequest` / `UpdateCardRequest`**:
  - `@NotBlank(message = "Tiêu đề thẻ không được để trống") @Size(max = 200, message = "Tiêu đề thẻ không được vượt quá 200 ký tự") String title`
  - `@Size(max = 10000, message = "Mô tả thẻ không được vượt quá 10000 ký tự") String description` (tùy chọn)
  - Compact constructor: trim `title` khi khác `null`; trim `description` khi khác `null` và chuyển chuỗi rỗng sau trim thành `null`.
- **`CardResponse`**: `Long id`, `Long listId`, `String title`, `String description`, `Long position`, `Long assigneeId`, `Instant dueDate`, `Instant createdAt`, `Instant updatedAt`.

### 3.3. Luồng xử lý Service & Controller
Hằng số bước nhảy vị trí: `POSITION_STEP = 1000L`. Dùng `@RequiredArgsConstructor` (constructor injection).

- **`BoardListService`**:
  - `getBoardLists(Long boardId, Long userId)` (`@Transactional(readOnly = true)`):
    1. Gọi `boardAccessService.requireMember(boardId, userId)`.
    2. Truy vấn `lists = boardListRepository.findAllByBoardIdOrderByPositionAscIdAsc(boardId)`. Nếu rỗng, trả ngay `List.of()` (tránh gọi truy vấn `IN ()` rỗng).
    3. Truy vấn tất cả thẻ bằng **1 câu query duy nhất** `cardRepository.findAllByListIdInOrderByPositionAscIdAsc(listIds)`, gom nhóm theo `listId` giữ nguyên thứ tự thẻ, map sang `List<ListWithCardsResponse>` (cột chưa có thẻ trả `cards: []`).
  - `createList(Long boardId, Long userId, CreateListRequest request)` (`@Transactional`):
    1. Gọi `BoardMember member = boardAccessService.requireMember(boardId, userId)`.
    2. Tính `position = boardListRepository.findMaxPositionByBoardId(boardId) + 1000L`.
    3. Lưu `BoardList` gắn với `member.getBoard()`, trả `ListResponse`.
  - `updateList(Long listId, Long userId, UpdateListRequest request)` (`@Transactional`):
    1. Tìm cột qua `findByIdWithBoard(listId)` — không thấy ném `ResourceNotFoundException("Không tìm thấy cột")`.
    2. Gọi `boardAccessService.requireMember(list.getBoard().getId(), userId)`.
    3. Cập nhật `title`, gọi `boardListRepository.saveAndFlush(list)` để `@PreUpdate` cập nhật `updatedAt` ngay trong response. Trả `ListResponse`.
  - `deleteList(Long listId, Long userId)` (`@Transactional`):
    1. Tìm cột qua `findByIdWithBoard(listId)` — không thấy ném `ResourceNotFoundException("Không tìm thấy cột")`.
    2. Gọi `boardAccessService.requireMember(list.getBoard().getId(), userId)`.
    3. Gọi `cardRepository.deleteByListId(listId)`, `cardRepository.flush()`, rồi `boardListRepository.delete(list)` và `boardListRepository.flush()`.
- **`CardService`**:
  - `createCard(Long listId, Long userId, CreateCardRequest request)` (`@Transactional`):
    1. Tìm cột qua `boardListRepository.findByIdWithBoard(listId)` — không thấy ném `ResourceNotFoundException("Không tìm thấy cột")`.
    2. Gọi `boardAccessService.requireMember(list.getBoard().getId(), userId)`.
    3. Tính `position = cardRepository.findMaxPositionByListId(listId) + 1000L`.
    4. Tạo `Card` (`assignee = null`, `dueDate = null`), lưu và trả `CardResponse`.
  - `getCardById(Long cardId, Long userId)` (`@Transactional(readOnly = true)`):
    1. Tìm thẻ qua `cardRepository.findByIdWithListAndBoard(cardId)` — không thấy ném `ResourceNotFoundException("Không tìm thấy thẻ")`.
    2. Gọi `boardAccessService.requireMember(card.getList().getBoard().getId(), userId)`.
    3. Trả `CardResponse`.
  - `updateCard(Long cardId, Long userId, UpdateCardRequest request)` (`@Transactional`):
    1. Tìm thẻ qua `cardRepository.findByIdWithListAndBoard(cardId)` — không thấy ném `ResourceNotFoundException("Không tìm thấy thẻ")`.
    2. Gọi `boardAccessService.requireMember(card.getList().getBoard().getId(), userId)`.
    3. Cập nhật `title`, `description`, gọi `cardRepository.saveAndFlush(card)` để `updatedAt` cập nhật ngay trong response. Trả `CardResponse`.
  - `deleteCard(Long cardId, Long userId)` (`@Transactional`):
    1. Tìm thẻ qua `cardRepository.findByIdWithListAndBoard(cardId)` — không thấy ném `ResourceNotFoundException("Không tìm thấy thẻ")`.
    2. Gọi `boardAccessService.requireMember(card.getList().getBoard().getId(), userId)`.
    3. Gọi `cardRepository.delete(card)` và `cardRepository.flush()`.
- **Controllers** (`@RequestMapping("/api")`, lấy `userId` từ `@AuthenticationPrincipal CustomUserDetails principal`):
  - `BoardListController`: `GET /boards/{boardId}/lists` (`200`), `POST /boards/{boardId}/lists` (`201`), `PUT /lists/{listId}` (`200`), `DELETE /lists/{listId}` (`204`).
  - `CardController`: `POST /lists/{listId}/cards` (`201`), `GET /cards/{cardId}` (`200`), `PUT /cards/{cardId}` (`200`), `DELETE /cards/{cardId}` (`204`).

### 3.4. Trường hợp lỗi bắt buộc xử lý đúng
- **Chưa đăng nhập gọi bất kỳ API cột/thẻ nào:** trả `401 Unauthorized` đúng chuẩn `ErrorResponse`.
- **Input không hợp lệ (`title` rỗng, `"   "`, > 150 ký tự với cột hoặc > 200 ký tự với thẻ, mô tả > 10000 ký tự):** trả `400 Bad Request` kèm `fieldErrors`.
- **Sai kiểu ID trên URL (`/api/lists/abc`, `/api/cards/abc`):** trả `400 Bad Request` đúng chuẩn `ErrorResponse`.
- **Board / List / Card không tồn tại:** trả `404 Not Found` đúng chuẩn `ErrorResponse`.
- **Người ngoài bảng thao tác trên board/list/card của người khác:** trả `403 Forbidden`, không lộ dữ liệu và không làm thay đổi DB.
- **Thành viên vai trò `MEMBER`:** được quyền xem, tạo, sửa và xóa cột/thẻ trong bảng mà họ là thành viên (`200`/`201`/`204`).
- **Bảng chưa có cột hoặc cột chưa có thẻ:** `GET /api/boards/{boardId}/lists` trả `200 OK` với `[]` hoặc `cards: []`, không phát sinh lỗi SQL `IN ()`.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Build và toàn bộ test tự động pass (giữ nguyên toàn bộ test Mốc 1, 2, 3A):**
   - Lệnh: `docker compose up -d && cd backend && ./mvnw test` (Windows: `mvnw.cmd test`)
   - Đạt khi: `BUILD SUCCESS`, pass toàn bộ test cũ và 2 file test mới:
     - `BoardListIntegrationTest`: `401` khi chưa đăng nhập; bảng rỗng trả `[]`; tạo 3 cột liên tiếp sinh `position` = `1000, 2000, 3000`; `GET /api/boards/{boardId}/lists` trả đúng thứ tự cột và thẻ lồng bên trong; validate raw JSON `"title": "   "` trả `400`; ID sai kiểu trả `400`; bảng/cột không tồn tại trả `404`; người ngoài bảng bị chặn `403` trên cả `GET`/`POST`/`PUT`/`DELETE`; thành viên `MEMBER` thao tác cột thành công; xóa cột dọn sạch thẻ con; xóa bảng (`DELETE /api/boards/{boardId}`) sau khi `entityManager.flush(); entityManager.clear();` xác minh cột và thẻ con đều bị xóa sạch theo `ON DELETE CASCADE`.
     - `CardIntegrationTest`: `401` khi chưa đăng nhập; tạo 2 thẻ trong cùng cột sinh `position` = `1000, 2000` (kèm chuẩn hóa `description` rỗng thành `null`, `assigneeId`/`dueDate` là `null`); xem/sửa/xóa thẻ thành công (`updatedAt` không cũ hơn giá trị trước khi sửa); validate raw JSON `"title": "   "` và tiêu đề > 200 ký tự trả `400`; cột/thẻ không tồn tại trả `404`; người ngoài bảng bị chặn `403` khi tạo/xem/sửa/xóa thẻ; thành viên `MEMBER` tạo/xem/sửa/xóa thẻ thành công.
2. **Khởi động ứng dụng & kiểm tra Hibernate `validate` với 2 Entity mới (`BoardList`, `Card`):**
   - Lệnh: `cd backend && ./mvnw spring-boot:run`
   - Đạt khi: ứng dụng khởi động sạch trên cổng `8080`, không có lỗi schema validation đối với bảng `lists` và `cards` (bao gồm `description TEXT`, `assignee_id`, `due_date`).
3. **Kiểm tra thực tế luồng Kanban bằng `curl` với 2 tài khoản (`userA` và `userB`):**
   - `userA` tạo bảng -> tạo 2 cột (`Todo`, `Doing`) -> tạo 2 thẻ trong cột `Todo`.
   - `userA` gọi `GET /api/boards/{boardId}/lists` -> trả `200 OK`, 2 cột đúng `position` (`1000`, `2000`), cột `Todo` chứa 2 thẻ (`1000`, `2000`), cột `Doing` có `cards: []`.
   - `userB` gọi `GET /api/boards/{boardId}/lists`, `POST /api/lists/{listId}/cards`, `GET/PUT/DELETE /api/cards/{cardId}` -> tất cả trả `403 Forbidden`.
   - `userA` sửa tiêu đề cột (`PUT /api/lists/{listId}`), sửa thẻ (`PUT /api/cards/{cardId}`), xóa thẻ (`DELETE /api/cards/{cardId}` -> `204`), xóa cột (`DELETE /api/lists/{listId}` -> `204`).
4. **Dọn dữ liệu test thủ công & kiểm tra phạm vi:**
   - Xóa tài khoản test thủ công (nếu đã tạo ngoài test tự động) khỏi PostgreSQL.
   - Kiểm tra `git status`: không có file nào tạo/sửa ngoài mục 2; `ddl-auto` giữ `validate`; `V1__init_schema.sql` không bị sửa; `.agent/rules/PROJECT.md` được cập nhật ngắn gọn trạng thái Mốc 3B.
