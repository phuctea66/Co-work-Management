# SPEC3C: Mốc 3C — API Di chuyển thẻ (`PATCH /api/cards/{cardId}/move`) & Dồn vị trí

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Triển khai API `PATCH /api/cards/{cardId}/move` để di chuyển thẻ trong cùng cột hoặc chuyển sang cột khác thuộc cùng một bảng, chạy gọn trong một `@Transactional` duy nhất.
- Áp dụng đúng cơ chế giãn cách lớn (`1000, 2000, 3000...`): bình thường chỉ `UPDATE` đúng 1 dòng thẻ được di chuyển (chèn giữa lấy trung bình cộng, chèn đầu lấy `nextPos / 2`, chèn cuối lấy `prevPos + 1000`); chỉ sắp xếp lại (`rebalance`) toàn bộ thẻ trong cột đích khi khoảng cách `< 2`.
- Chặn chặt ở tầng Service: kiểm tra người dùng là thành viên bảng và cả cột nguồn lẫn cột đích đều thuộc cùng một bảng.
- Bổ sung `BadRequestException` (`400 Bad Request`) vào `GlobalExceptionHandler` theo đúng chuẩn `ErrorResponse`.
- Viết bộ integration test chuyên sâu (`CardMoveIntegrationTest`) kiểm chứng kéo cùng cột, kéo khác cột, trường hợp không đổi chỗ (no-op), tự động rebalance khi khoảng cách `< 2`, chặn kéo chéo bảng và xác minh thứ tự bền vững khi tải lại qua `GET /api/boards/{boardId}/lists`.

### KHÔNG làm trong mốc này
- KHÔNG làm API đổi vị trí cột (`lists`), KHÔNG làm WebSocket hay tính năng gán `assigneeId`/`dueDate`.
- KHÔNG sửa `V1__init_schema.sql`, không tạo file migration Flyway mới, giữ nguyên `spring.jpa.hibernate.ddl-auto=validate`.
- KHÔNG sửa code trong `auth/`, `user/`, `security/`, `board/` hay `list/`.
- KHÔNG tạo bất kỳ file nào trong `frontend/`.
- KHÔNG dùng `@Data` trên Entity, KHÔNG dùng `@Autowired` trên field, KHÔNG trả Entity trực tiếp ra API.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Tạo mới
- `backend/src/main/java/com/taskboard/common/exception/BadRequestException.java`
- `backend/src/main/java/com/taskboard/card/dto/MoveCardRequest.java`
- `backend/src/test/java/com/taskboard/card/CardMoveIntegrationTest.java`

### Chỉnh sửa
- `backend/src/main/java/com/taskboard/common/exception/GlobalExceptionHandler.java` (thêm handler cho `BadRequestException` -> `400 Bad Request`)
- `backend/src/main/java/com/taskboard/card/CardRepository.java` (thêm `findAllByListIdOrderByPositionAscIdAsc`)
- `backend/src/main/java/com/taskboard/card/CardService.java` (thêm `moveCard` kèm logic tính vị trí và rebalance)
- `backend/src/main/java/com/taskboard/card/CardController.java` (thêm endpoint `PATCH /api/cards/{cardId}/move`)
- `.agent/rules/PROJECT.md` (chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 3C sau khi toàn bộ tiêu chí nghiệm thu đạt)

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Xử lý lỗi bổ sung (`common/exception/`)
- `BadRequestException`: kế thừa `RuntimeException`.
- Trong `GlobalExceptionHandler`: thêm `@ExceptionHandler(BadRequestException.class)` trả về `400 Bad Request` với `ex.getMessage()` và `fieldErrors` rỗng theo đúng cấu trúc `ErrorResponse`.

### 3.2. Repository & DTO (`card/`)
- `CardRepository`: bổ sung:
  - `List<Card> findAllByListIdOrderByPositionAscIdAsc(Long listId)`
- `MoveCardRequest` (Java `record`):
  - `@NotNull(message = "Cột đích không được để trống") Long targetListId`
  - `@NotNull(message = "Vị trí đích không được để trống") @Min(value = 0, message = "Vị trí đích phải lớn hơn hoặc bằng 0") Integer targetIndex`
  - Quy ước `targetIndex`: chỉ số 0-based tại cột đích sau khi đã tách thẻ đang di chuyển ra khỏi danh sách (`0` = lên đầu cột; nếu lớn hơn số thẻ còn lại trong cột đích thì tự động kẹp về cuối cột `siblings.size()`).

### 3.3. Thuật toán & Luồng xử lý `CardService.moveCard` (`@Transactional`)
Hằng số dùng lại trong `CardService`: `POSITION_STEP = 1000L`, `MIN_POSITION_GAP = 2L`.

1. **Tải dữ liệu & kiểm tra tồn tại:**
   - Tìm thẻ qua `cardRepository.findByIdWithListAndBoard(cardId)` -> không thấy ném `ResourceNotFoundException("Không tìm thấy thẻ")`.
   - Tìm cột đích qua `boardListRepository.findByIdWithBoard(request.targetListId())` -> không thấy ném `ResourceNotFoundException("Không tìm thấy cột đích")`.
2. **Kiểm tra quyền & cùng bảng (bắt buộc đúng thứ tự):**
   - `Long sourceBoardId = card.getList().getBoard().getId();`
   - `Long targetBoardId = targetList.getBoard().getId();`
   - Gọi `boardAccessService.requireMember(sourceBoardId, userId)` (chặn người ngoài bảng nguồn bằng `403`).
   - Nếu `!sourceBoardId.equals(targetBoardId)`:
     - Gọi `boardAccessService.requireMember(targetBoardId, userId)` (nếu cột đích thuộc bảng của người khác -> trả `403`, không lộ thông tin bảng khác).
     - Sau đó ném `BadRequestException("Không thể di chuyển thẻ sang cột thuộc bảng khác")` (nếu user là thành viên cả 2 bảng -> trả `400`).
3. **Lấy danh sách thẻ tại cột đích & xử lý no-op:**
   - Lấy `List<Card> orderedTargetCards = cardRepository.findAllByListIdOrderByPositionAscIdAsc(targetList.getId())`.
   - Xác định `boolean sameList = card.getList().getId().equals(targetList.getId())`.
   - Nếu `sameList`: tìm vị trí hiện tại `currentIndex` của `card` trong `orderedTargetCards`.
   - Tạo danh sách `siblings` gồm các phần tử của `orderedTargetCards` trừ `card` (so theo `id`).
   - Tính `int targetIndex = Math.min(request.targetIndex(), siblings.size())`.
   - Nếu `sameList && currentIndex == targetIndex`: **no-op**, không ghi DB, trả ngay `CardResponse.from(card)`.
4. **Tính `position` mới hoặc `rebalance`:**
   - **Cột đích đang trống (`siblings.isEmpty()`):**
     - Gán `card.setList(targetList)`, `card.setPosition(POSITION_STEP)` (`1000L`), gọi `cardRepository.saveAndFlush(card)`.
   - **Chèn lên đầu cột (`targetIndex == 0`):**
     - `long nextPos = siblings.get(0).getPosition();`
     - Nếu `nextPos < MIN_POSITION_GAP` (`< 2`): gọi `rebalanceTargetList(targetList, siblings, card, 0)`.
     - Ngược lại: gán `card.setList(targetList)`, `card.setPosition(nextPos / 2L)`, gọi `cardRepository.saveAndFlush(card)`.
   - **Chèn xuống cuối cột (`targetIndex == siblings.size()`):**
     - `long prevPos = siblings.get(siblings.size() - 1).getPosition();`
     - Nếu `prevPos > Long.MAX_VALUE - POSITION_STEP`: gọi `rebalanceTargetList(targetList, siblings, card, siblings.size())`.
     - Ngược lại: gán `card.setList(targetList)`, `card.setPosition(prevPos + POSITION_STEP)`, gọi `cardRepository.saveAndFlush(card)`.
   - **Chèn giữa 2 thẻ (`0 < targetIndex < siblings.size()`):**
     - `long prevPos = siblings.get(targetIndex - 1).getPosition();`
     - `long nextPos = siblings.get(targetIndex).getPosition();`
     - `long gap = nextPos - prevPos;`
     - Nếu `gap < MIN_POSITION_GAP` (`< 2`): gọi `rebalanceTargetList(targetList, siblings, card, targetIndex)`.
     - Ngược lại: gán `card.setList(targetList)`, `card.setPosition(prevPos + (gap / 2L))`, gọi `cardRepository.saveAndFlush(card)`.
5. **Hàm nội bộ `rebalanceTargetList(BoardList targetList, List<Card> siblings, Card movedCard, int targetIndex)`:**
   - Gán `movedCard.setList(targetList)`.
   - Tạo danh sách mới `reordered` từ `siblings`, chèn `movedCard` vào vị trí `targetIndex`.
   - Duyệt `i` từ `0` đến `reordered.size() - 1`: gán `reordered.get(i).setPosition((i + 1L) * POSITION_STEP)` (`1000, 2000, 3000...`).
   - Gọi `cardRepository.saveAllAndFlush(reordered)` trong cùng transaction.
6. **Trả về:** `CardResponse.from(card)`.

### 3.4. Endpoint (`CardController`)
- `PATCH /api/cards/{cardId}/move`
  - Nhận `@PathVariable Long cardId`, `@AuthenticationPrincipal CustomUserDetails principal`, `@Valid @RequestBody MoveCardRequest request`.
  - Trả về `200 OK` + `CardResponse`.

### 3.5. Trường hợp lỗi bắt buộc xử lý đúng
- **Chưa đăng nhập:** trả `401 Unauthorized` đúng chuẩn `ErrorResponse`.
- **`targetListId` null, `targetIndex` null hoặc `< 0`, hoặc `cardId` sai kiểu (`/api/cards/abc/move`):** trả `400 Bad Request` đúng chuẩn `ErrorResponse` (có `fieldErrors` khi lỗi validation).
- **`cardId` hoặc `targetListId` không tồn tại:** trả `404 Not Found`.
- **Người ngoài bảng di chuyển thẻ của bảng khác, hoặc kéo thẻ vào cột của bảng người khác:** trả `403 Forbidden`, dữ liệu DB không đổi.
- **Cùng một user sở hữu 2 bảng nhưng kéo thẻ từ Bảng 1 sang cột của Bảng 2:** trả `400 Bad Request`, dữ liệu DB không đổi.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Build và toàn bộ test tự động pass (giữ nguyên toàn bộ 43 test cũ + thêm bộ test di chuyển thẻ):**
   - Lệnh: `docker compose up -d && cd backend && ./mvnw test` (Windows: `mvnw.cmd test`)
   - Đạt khi: `BUILD SUCCESS`, pass 43 test cũ và toàn bộ test mới trong `CardMoveIntegrationTest`, gồm đủ các nhóm case:
     - `401` khi chưa đăng nhập.
     - `400` khi thiếu `targetListId`, thiếu `targetIndex`, `targetIndex = -1`, hoặc `cardId = abc`.
     - `404` khi `cardId` hoặc `targetListId` không tồn tại.
     - `403` khi người ngoài bảng kéo thẻ, hoặc kéo thẻ sang cột thuộc bảng của người khác (xác minh `listId`/`position` trong DB không đổi).
     - `400` khi user kéo thẻ giữa 2 bảng khác nhau cùng thuộc quyền user đó (xác minh DB không đổi).
     - Kéo trong cùng cột: lên đầu (`500`), chèn giữa (`1500` — xác minh `position` của các thẻ lân cận **không bị thay đổi**), xuống cuối (`+1000`, kể cả khi `targetIndex` lớn hơn số thẻ), và no-op (kéo về đúng vị trí cũ không làm đổi `position`).
     - Kéo sang cột khác trong cùng bảng: sang cột rỗng (`1000`) và chèn vào giữa cột có sẵn thẻ; gọi `GET /api/boards/{boardId}/lists` xác minh cột nguồn đã mất thẻ và cột đích trả đúng thứ tự mới.
     - Thành viên `MEMBER` di chuyển thẻ thành công (`200 OK`).
     - Rebalance tự động: chèn giữa 2 thẻ có `position` `1000` và `1001` (khoảng cách `< 2`) -> cả cột được đặt lại `1000, 2000, 3000`; chèn lên đầu khi thẻ đầu có `position = 1` -> cả cột được đặt lại `1000, 2000...` đúng thứ tự khi truy vấn lại `GET /api/boards/{boardId}/lists`.
2. **Kiểm tra thực tế bằng `curl` (tải lại bảng vẫn giữ đúng thứ tự):**
   - Khởi chạy app: `cd backend && ./mvnw spring-boot:run`.
   - Tạo 1 bảng, 2 cột (`Todo`, `Doing`) và 3 thẻ trong `Todo` (`C1`, `C2`, `C3` với vị trí `1000, 2000, 3000`).
   - Gọi `PATCH /api/cards/{C3}/move` với `{"targetListId": <TodoId>, "targetIndex": 1}` -> trả `200`, `position: 1500`.
   - Gọi `PATCH /api/cards/{C1}/move` với `{"targetListId": <DoingId>, "targetIndex": 0}` -> trả `200`, `listId: <DoingId>`, `position: 1000`.
   - Gọi `GET /api/boards/{boardId}/lists` -> xác minh `Todo` có thứ tự `[C3(1500), C2(2000)]` và `Doing` có `[C1(1000)]`.
3. **Dọn dữ liệu test thủ công & kiểm tra phạm vi:**
   - Xóa tài khoản/dữ liệu test thủ công khỏi PostgreSQL (nếu đã tạo ngoài test tự động).
   - Kiểm tra `git status`: chỉ có đúng các file trong mục 2; `ddl-auto` giữ `validate`; `V1__init_schema.sql` không bị sửa; `.agent/rules/PROJECT.md` được cập nhật ngắn gọn trạng thái Mốc 3C.
