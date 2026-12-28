# SPEC4B: Mốc 4B — Tích hợp `dnd-kit` Kéo thả Thẻ (Optimistic Update & Rollback)

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Cài đặt và tích hợp `@dnd-kit/core`, `@dnd-kit/sortable`, `@dnd-kit/utilities` vào `frontend/`.
- Bổ sung hàm `moveCard(cardId, { targetListId, targetIndex })` vào `frontend/src/api/cardApi.js` gọi `PATCH /api/cards/{cardId}/move`.
- Tách riêng logic kéo thả (`SortableCard.jsx`, `utils/kanbanDnd.js`) khỏi component hiển thị thẻ (`CardItem.jsx`).
- Hỗ trợ kéo thả thẻ mượt mà trong **cùng cột** (đổi thứ tự lên đầu, giữa, cuối) và **sang cột khác** (kể cả cột đang trống), có `DragOverlay` hiển thị thẻ đang kéo.
- Áp dụng **optimistic update** kèm **rollback** về đúng trạng thái ban đầu trước khi kéo nếu API trả lỗi (mất mạng, `400`, `403`, `404`, `500`), hiển thị thông báo lỗi rõ ràng.
- Đảm bảo bấm chuột bình thường vào thẻ vẫn mở `CardModal` (không bị kéo nhầm) và sau khi tải lại trang (`F5`), thứ tự thẻ khớp hoàn toàn với PostgreSQL.

### KHÔNG làm trong mốc này
- KHÔNG làm kéo thả sắp xếp lại thứ tự cột (`lists`).
- KHÔNG chỉnh sửa bất kỳ file nào trong `backend/` hoặc `docker-compose.yml`.
- KHÔNG dùng TypeScript (chỉ dùng `.js` / `.jsx`).
- KHÔNG thêm WebSocket, mời thành viên, gán `assigneeId`, hạn chót `dueDate`, hay tự ý refactor các trang `/login`, `/register`, `/boards`.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Tạo mới
- `frontend/src/utils/kanbanDnd.js`
- `frontend/src/components/SortableCard.jsx`

### Chỉnh sửa
- `frontend/package.json` (thêm `@dnd-kit/core`, `@dnd-kit/sortable`, `@dnd-kit/utilities`)
- `frontend/package-lock.json` (cập nhật tự động qua `npm install`)
- `frontend/src/api/cardApi.js` (thêm `moveCard`)
- `frontend/src/components/CardItem.jsx` (chỉ hiển thị thẻ thuần túy, hỗ trợ trạng thái `isOverlay` / `isDragging`)
- `frontend/src/components/ListColumn.jsx` (gắn `useDroppable` + `SortableContext`, dùng `SortableCard`, highlight cột khi đang kéo thẻ đè lên)
- `frontend/src/pages/BoardDetailPage.jsx` (gắn `DndContext`, `DragOverlay`, xử lý `onDragStart` / `onDragOver` / `onDragEnd` / `onDragCancel`, optimistic update + rollback + khóa kéo khi request move đang chạy)
- `.agent/rules/PROJECT.md` (chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 4B sau khi toàn bộ tiêu chí nghiệm thu đạt)

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Dependencies & API (`package.json`, `cardApi.js`)
- Cài đặt trong `frontend/`: `@dnd-kit/core`, `@dnd-kit/sortable`, `@dnd-kit/utilities`.
- `frontend/src/api/cardApi.js`: bổ sung hàm `export async function moveCard(cardId, data)` gọi `apiClient.patch('/api/cards/' + cardId + '/move', data)` và trả về `response.data`.

### 3.2. Quy ước ID & Hàm thuần xử lý kéo thả (`src/utils/kanbanDnd.js`)
- **Chống trùng ID giữa `lists` và `cards` (bắt buộc):** vì khóa chính của cả 2 bảng đều bắt đầu từ `1, 2, 3...`, mọi ID đưa vào `dnd-kit` phải có tiền tố:
  - ID cột droppable: `list-${listId}` (helper `toListDndId(listId)`)
  - ID thẻ sortable: `card-${cardId}` (helper `toCardDndId(cardId)`)
  - Helper parse ngược `parseDndId(dndId)` trả `{ type: 'list' | 'card', id: Number }` hoặc `null`.
- Các hàm thuần (không mutate trực tiếp mảng cũ — luôn trả mảng mới để đảm bảo snapshot rollback không bị biến đổi):
  - `cloneLists(lists)`: sao chép sâu mảng cột và mảng `cards` bên trong để lưu snapshot trước khi kéo.
  - `findCardLocation(lists, cardId)`: trả `{ listId, index, card }` hoặc `null`.
  - `moveCardOptimistically(lists, activeCardId, overDndId)`:
    - Xác định cột nguồn của `activeCardId` và đích dựa trên `overDndId` (nếu `over` là `list-*` -> chèn vào cuối cột đích; nếu `over` là `card-*` -> chèn tại vị trí của thẻ đích trong cột đích).
    - Nếu cùng cột và cùng chỉ số thì trả lại `lists` cũ (tránh re-render thừa trong `onDragOver`).
    - Cập nhật `card.listId = targetListId` trên bản sao của thẻ khi chuyển cột.

### 3.3. Tách lớp Component (`CardItem.jsx`, `SortableCard.jsx`, `ListColumn.jsx`)
- **`CardItem.jsx`:**
  - Component thuần hiển thị (không import `dnd-kit`, không gọi API).
  - Props: `card`, `isDragging = false`, `isOverlay = false`.
  - Dùng `<div>` làm khung thẻ (tránh lồng `<button>` bên trong phần tử đã có `role="button"` của `useSortable`). Khi `isOverlay === true` thêm hiệu ứng nổi nhẹ (`shadow-lg ring-2 ring-indigo-500/40 rotate-1 cursor-grabbing`); khi `isDragging === true` làm mờ vị trí gốc (`opacity-40 border-dashed border-indigo-300`).
- **`SortableCard.jsx`:**
  - Dùng `useSortable({ id: toCardDndId(card.id), data: { type: 'card', cardId: card.id, listId: card.listId }, disabled })`.
  - Áp dụng `CSS.Transform.toString(transform)` và `transition`, gắn `setNodeRef`, `attributes`, `listeners` và `touch-none` (hoặc `select-none`).
  - Xử lý mở modal: bấm chuột (`onClick`) gọi `onSelectCard(card)` (nhờ `PointerSensor` có `distance: 6`, thao tác kéo sẽ không kích hoạt `onClick`), đồng thời hỗ trợ bấm phím `Enter` khi focus nếu không đang kéo.
- **`ListColumn.jsx`:**
  - Nhận thêm prop `isDragDisabled = false`.
  - Gắn `useDroppable({ id: toListDndId(list.id), data: { type: 'list', listId: list.id } })` vào vùng chứa danh sách thẻ của cột (giữ chiều cao tối thiểu ví dụ `min-h-24` để cột trống vẫn dễ thả thẻ vào).
  - Khi `isOver === true`, highlight nhẹ vùng thả (`bg-indigo-50/70 ring-2 ring-indigo-300/60`).
  - Bọc danh sách thẻ bằng `<SortableContext items={list.cards.map((c) => toCardDndId(c.id))} strategy={verticalListSortingStrategy}>` và render `SortableCard` thay cho `CardItem`.

### 3.4. Luồng kéo thả & Rollback (`BoardDetailPage.jsx`)
- **Sensors:** cấu hình `useSensors`:
  - `PointerSensor` với `activationConstraint: { distance: 6 }` (tránh xung đột giữa bấm mở `CardModal` và kéo thẻ).
  - `KeyboardSensor` với `coordinateGetter: sortableKeyboardCoordinates`.
- **Collision Detection:** viết hàm kết hợp ưu tiên `pointerWithin(args)` (chính xác khi kéo vào cột rỗng); nếu mảng kết quả rỗng thì fallback sang `closestCorners(args)`.
- **Quản lý state kéo thả:**
  - `activeCard` (để hiển thị trong `DragOverlay`).
  - `isMovingCard` (boolean — khóa kéo thẻ khác trong lúc request `PATCH /api/cards/{cardId}/move` đang chờ phản hồi để tránh 2 lần kéo chồng chéo làm hỏng snapshot rollback).
  - `dragSnapshotRef` (`useRef(null)`): lưu `{ lists: cloneLists(lists), cardId, sourceListId, sourceIndex }` tại thời điểm bắt đầu kéo.
- **4 sự kiện của `DndContext`:**
  1. **`onDragStart({ active })`:** nếu `isMovingCard` đang `true` thì bỏ qua; tìm thẻ theo `parseDndId(active.id)`, lưu `dragSnapshotRef.current` (kèm `cloneLists(lists)`), set `activeCard`, xóa `actionError`.
  2. **`onDragOver({ active, over })`:** nếu không có `over` hoặc `active.id === over.id`, bỏ qua. Chỉ cập nhật lạc quan state `lists` khi kéo **sang cột khác** (chuyển thẻ sang cột đích để người dùng thấy vị trí thả mượt mà); với cùng cột, `SortableContext` tự tạo hiệu ứng dịch chuyển và chốt vị trí ở `onDragEnd`.
  3. **`onDragCancel()`:** nếu có `dragSnapshotRef.current`, khôi phục `setLists(dragSnapshotRef.current.lists)`, xóa `dragSnapshotRef.current` và set `activeCard = null`.
  4. **`onDragEnd({ active, over })`:**
     - Lấy `snapshot = dragSnapshotRef.current`, đặt lại `dragSnapshotRef.current = null` và `setActiveCard(null)`.
     - Nếu `!snapshot` -> return.
     - Nếu `!over` (thả ra ngoài bảng) -> khôi phục `setLists(snapshot.lists)` và return.
     - Tính trạng thái cuối cùng `nextLists = moveCardOptimistically(lists, snapshot.cardId, over.id)` và gọi `setLists(nextLists)`.
     - Tìm vị trí cuối của `snapshot.cardId` trong `nextLists` -> `{ listId: targetListId, index: targetIndex }`.
     - **Kiểm tra no-op:** nếu `targetListId === snapshot.sourceListId && targetIndex === snapshot.sourceIndex` -> không gọi API, return.
     - **Gọi Backend:** set `isMovingCard = true`, gọi `const movedCard = await cardApi.moveCard(snapshot.cardId, { targetListId, targetIndex })`:
       - **Thành công:** cập nhật đúng bản ghi `movedCard` (`listId`, `position`, `updatedAt`) vào state `lists` mà giữ nguyên thứ tự hiển thị hiện tại.
       - **Thất bại:** **rollback** `setLists(snapshot.lists)` và đặt `setActionError(err.message || 'Không thể di chuyển thẻ, đã khôi phục vị trí cũ')`.
       - `finally`: `setIsMovingCard(false)`.
- **Dọn gọn nhỏ ở `BoardDetailPage.jsx`:** trong `handleUpdateCard`, bỏ dòng thừa `setSelectedCard(updatedCard)` vì `CardModal` tự đóng ngay sau khi lưu thành công.

### 3.5. Trường hợp lỗi bắt buộc xử lý đúng
- **Thả thẻ ra ngoài vùng cột hợp lệ hoặc bấm `Escape` khi đang kéo:** thẻ quay về đúng cột và vị trí ban đầu, không gọi API.
- **Kéo thẻ sang cột khác rồi kéo ngược về đúng vị trí cũ trước khi thả:** nhận diện đúng là no-op (nhờ so với `dragSnapshotRef`), không gọi API thừa.
- **API `PATCH /api/cards/{cardId}/move` trả lỗi (mất kết nối Backend, lỗi `400`/`403`/`500`):** giao diện lập tức hoàn tác thẻ về đúng cột và thứ tự ban đầu (`snapshot.lists`), hiển thị banner báo lỗi và mở khóa lại thao tác kéo (`isMovingCard = false`).
- **Kéo thẻ vào cột đang trống (0 thẻ):** nhận diện được droppable `list-${id}`, gọi API với `targetIndex: 0`, thẻ hiển thị trong cột đích và biến mất khỏi cột nguồn.
- **Bấm chuột nhanh vào thẻ:** mở `CardModal` bình thường, không kích hoạt kéo thả hay gọi API move.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Cài đặt `dnd-kit` và build production không lỗi:**
   - Lệnh: `cd frontend && npm install && npm run build`
   - Đạt khi: `vite build` pass với exit code `0`, không lỗi import hay cảnh báo vỡ build trên React 19.
2. **Kiểm tra thực tế End-to-End trên trình duyệt (`http://localhost:5173` kết nối Backend `8080` + PostgreSQL):**
   - Tạo 1 bảng gồm 2 cột (`Todo`, `Doing`) và 3 thẻ trong `Todo` (`Thẻ 1`, `Thẻ 2`, `Thẻ 3`).
   - Xác minh đủ 6 kịch bản:
     1. **Bấm vào thẻ** -> mở `CardModal` bình thường, không gửi request `PATCH /move`.
     2. **Kéo trong cùng cột:** kéo `Thẻ 3` lên giữa `Thẻ 1` và `Thẻ 2` -> Network tab thấy 1 request `PATCH /api/cards/{id}/move` trả `200`; bấm **F5 tải lại trang**, thứ tự vẫn giữ nguyên `[Thẻ 1, Thẻ 3, Thẻ 2]`.
     3. **Kéo sang cột trống:** kéo `Thẻ 1` sang cột `Doing` (đang trống) -> `PATCH /move` với `targetIndex: 0` trả `200`; bấm **F5**, `Todo` còn `[Thẻ 3, Thẻ 2]` và `Doing` có `[Thẻ 1]`.
     4. **Kéo sang cột có sẵn thẻ (chèn lên đầu/giữa/cuối):** kéo `Thẻ 2` sang đầu cột `Doing` (trước `Thẻ 1`) -> bấm **F5**, `Doing` giữ đúng `[Thẻ 2, Thẻ 1]`.
     5. **No-op / Hủy kéo:** nhấc thẻ lên rồi thả lại đúng vị trí cũ (hoặc bấm `Escape`) -> không gửi request `PATCH /move`.
     6. **Kiểm tra Rollback khi API lỗi:** tạm tắt Backend (hoặc chặn request `/move` trên DevTools Network -> Offline) rồi kéo `Thẻ 3` sang `Doing` -> thẻ lập tức bật về lại cột `Todo` đúng vị trí cũ và hiện banner lỗi đỏ; bật lại Backend, kéo lại thành công.
3. **Backend test không bị ảnh hưởng & đúng phạm vi file:**
   - Lệnh: `cd backend && ./mvnw test` vẫn pass `52/52`.
   - Kiểm tra `git status`: chỉ có đúng các file trong mục 2; không sửa `backend/`; không dùng `.ts`/`.tsx`; dữ liệu test thủ công đã dọn sạch và `.agent/rules/PROJECT.md` được cập nhật ngắn gọn trạng thái Mốc 4B.
