# SPEC5B: Mốc 5B — Giao diện Làm việc nhóm (Thành viên bảng, Phân quyền, Giao việc & Hạn chót)

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Xây dựng tầng gọi API thành viên bảng (`frontend/src/api/memberApi.js`) nối với 4 endpoint Mốc 5A (`/api/boards/{boardId}/members`).
- Bổ sung giao diện quản lý thành viên trên `BoardDetailPage` (`BoardMembersModal.jsx`):
  - Hiển thị nút "Thành viên (N)" và vai trò hiện tại (`OWNER`/`MEMBER`) trên header bảng.
  - Xem danh sách thành viên (sắp xếp `OWNER` đứng đầu, có badge phân biệt vai trò và dấu "(Bạn)").
  - Với `OWNER`: mời thành viên mới theo `email` + chọn vai trò (`MEMBER`/`OWNER`), đổi vai trò thành viên (`OWNER`/`MEMBER`), xóa thành viên khác qua `ConfirmDialog`.
  - Với mọi thành viên: tự rời bảng qua `ConfirmDialog` (tự động chuyển hướng về `/boards` sau khi rời thành công); hiển thị ghi chú/khóa nút khi là `OWNER` duy nhất của bảng.
- Mở rộng `CardModal.jsx` cho phép gán/gỡ người phụ trách (`assigneeId` từ danh sách thành viên bảng) và đặt/sửa/xóa hạn chót (`dueDate`), gửi đúng định dạng ISO-8601 UTC lên `PUT /api/cards/{cardId}`.
- Mở rộng `CardItem.jsx` (giữ thuần hiển thị, giữ nguyên icon `GripVertical` và hiệu ứng hover/con trỏ từ Mốc 4B) để hiển thị badge hạn chót (phân màu quá hạn / sắp đến hạn / bình thường) và badge người phụ trách (chữ cái đầu + tên ngắn) đồng bộ cả trên cột lẫn trong `DragOverlay`.

### KHÔNG làm trong mốc này
- KHÔNG chỉnh sửa bất kỳ file nào trong `backend/` hoặc `docker-compose.yml`.
- KHÔNG tạo `Dockerfile` hay sửa `README.md` (để sang Mốc 5C).
- KHÔNG dùng TypeScript (chỉ dùng `.js` / `.jsx`).
- KHÔNG dùng `window.confirm` hay `window.alert` (mọi thao tác xóa/rời bảng đều đi qua `ConfirmDialog`).
- KHÔNG làm WebSocket realtime, thông báo chuông, lọc/tìm kiếm thẻ hay lời mời qua email SMTP.
- KHÔNG phá vỡ luồng kéo thả `dnd-kit` đã hoàn thiện ở Mốc 4B.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Tạo mới
- `frontend/src/api/memberApi.js`
- `frontend/src/utils/cardMeta.js`
- `frontend/src/components/BoardMembersModal.jsx`

### Chỉnh sửa
- `frontend/src/pages/BoardDetailPage.jsx`
- `frontend/src/components/ListColumn.jsx`
- `frontend/src/components/SortableCard.jsx`
- `frontend/src/components/CardItem.jsx`
- `frontend/src/components/CardModal.jsx`
- `.agent/rules/PROJECT.md` *(chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 5B sau khi toàn bộ tiêu chí nghiệm thu đạt)*

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Lớp API thành viên (`frontend/src/api/memberApi.js`)
Chỉ gọi qua `apiClient` từ `./client`, tuyệt đối không gọi `axios`/`fetch` trực tiếp trong component:
- `getBoardMembers(boardId)` -> `GET /api/boards/${boardId}/members` -> trả `response.data`.
- `addBoardMember(boardId, data)` -> `POST /api/boards/${boardId}/members` (`{ email, role }`) -> trả `response.data`.
- `updateBoardMemberRole(boardId, userId, data)` -> `PATCH /api/boards/${boardId}/members/${userId}` (`{ role }`) -> trả `response.data`.
- `removeBoardMember(boardId, userId)` -> `DELETE /api/boards/${boardId}/members/${userId}`.

### 3.2. Hàm thuần xử lý hiển thị hạn chót & người phụ trách (`frontend/src/utils/cardMeta.js`)
- `getInitials(fullName)`: lấy tối đa 2 chữ cái đầu viết hoa từ tên (ví dụ `"Alice Nguyen"` -> `"AN"`, chuỗi rỗng -> `"?"`).
- `toDateTimeLocalValue(isoString)`: chuyển chuỗi ISO-8601 UTC từ Backend sang chuỗi giờ địa phương `YYYY-MM-DDTHH:mm` cho `<input type="datetime-local">` (trả `""` nếu null/không hợp lệ).
- `fromDateTimeLocalValue(localValue)`: chuyển giá trị từ `<input type="datetime-local">` sang chuỗi ISO-8601 UTC (`new Date(localValue).toISOString()`), trả `null` nếu rỗng/không hợp lệ.
- `getDueDateMeta(isoString, now = new Date())`: trả `null` nếu không có `dueDate`; ngược lại trả `{ label, status }` với:
  - `label`: chuỗi ngày giờ ngắn gọn theo locale `vi-VN` (ví dụ `28/12 18:00` hoặc có thêm năm nếu khác năm hiện tại).
  - `status`: `'overdue'` nếu `dueDate < now`, `'soon'` nếu còn hạn trong vòng `24` giờ tới, `'normal'` nếu xa hơn `24` giờ.
- `sortBoardMembers(members)`: sắp xếp giữ `OWNER` đứng trước `MEMBER`, cùng vai trò sắp theo `joinedAt` tăng dần rồi `userId` tăng dần (khớp thứ tự Backend).

### 3.3. Modal Quản lý thành viên (`frontend/src/components/BoardMembersModal.jsx`)
- Props: `isOpen`, `boardTitle`, `members`, `currentUserId`, `myRole`, `onClose`, `onAddMember`, `onUpdateRole`, `onRemoveMember`.
- **Trạng thái & Đóng modal:**
  - Hiển thị overlay chuẩn đồng bộ với `CardModal.jsx` (icon `Users`, `UserPlus`, `Crown`, `Trash2`, `LogOut`, `X` từ `lucide-react`).
  - Hỗ trợ đóng bằng nút `X`, phím `Escape` hoặc bấm nền ngoài — **chặn đóng khi `ConfirmDialog` đang mở hoặc đang gửi request**.
- **Form mời thành viên (chỉ hiển thị khi `myRole === 'OWNER'`):**
  - Ô nhập `email` (`type="email"`, placeholder `"Nhập email thành viên..."`), select chọn vai trò (`MEMBER` mặc định, hoặc `OWNER`) và nút "Mời".
  - Hiển thị rõ lỗi trả về từ Backend (`400` email sai định dạng, `404` không tìm thấy tài khoản, `409` đã là thành viên bảng, `403` không đủ quyền); sau khi mời thành công xóa ô email và thông báo nhẹ/hiển thị thành viên mới ngay trong danh sách.
- **Danh sách thành viên:**
  - Mỗi dòng hiển thị avatar chữ cái đầu (`getInitials`), `fullName` (kèm nhãn `Bạn` nếu `member.userId === currentUserId`), `email`, và vai trò.
  - Tính `ownerCount = members.filter((m) => m.role === 'OWNER').length` và `isSoleOwner = member.role === 'OWNER' && ownerCount <= 1`.
  - **Với `myRole === 'OWNER'`:**
    - Cột vai trò là `<select>` (`OWNER` / `MEMBER`), bị `disabled` khi `isSoleOwner` (kèm `title="Bảng phải có ít nhất một chủ sở hữu"`) hoặc đang cập nhật dòng đó.
    - Nút thao tác: nếu là người khác -> nút xóa (`Trash2`) mở `ConfirmDialog`; nếu là chính mình -> nút "Rời bảng" (`LogOut`), bị `disabled` nếu `isSoleOwner`.
  - **Với `myRole === 'MEMBER'`:**
    - Vai trò chỉ hiển thị dạng badge tĩnh (`OWNER`/`MEMBER`), không có form mời và không có nút xóa người khác.
    - Chỉ hiển thị nút "Rời bảng" (`LogOut`) trên dòng của chính mình (mở `ConfirmDialog` xác nhận trước khi gọi API).
- **Xác nhận bằng `ConfirmDialog`:**
  - Xóa thành viên khác: cảnh báo rõ các thẻ đang giao cho người này trong bảng sẽ được tự động gỡ người phụ trách.
  - Tự rời bảng: cảnh báo sẽ mất quyền truy cập bảng và các thẻ đang giao sẽ được gỡ người phụ trách.

### 3.4. Mở rộng `CardModal.jsx` & `CardItem.jsx` (Giao việc & Hạn chót)
- **`CardModal.jsx`:**
  - Nhận thêm prop `members = []`.
  - Bổ sung 2 trường trong form chỉnh sửa thẻ:
    - **Người phụ trách (`assigneeId`):** `<select>` gồm lựa chọn mặc định `""` (`"Chưa giao"`) và danh sách `members` hiển thị `fullName — email`.
    - **Hạn chót (`dueDate`):** `<input type="datetime-local">` khởi tạo từ `toDateTimeLocalValue(card.dueDate)`, kèm nút nhỏ `"Xóa hạn"` để đặt nhanh về rỗng khi đang có hạn; hiển thị nhãn trạng thái (`Quá hạn` / `Sắp đến hạn`) ngay cạnh label nếu áp dụng.
  - Khi bấm Lưu: gửi `{ title, description, assigneeId: assigneeId === '' ? null : Number(assigneeId), dueDate: fromDateTimeLocalValue(dueDateInput) }` lên `onUpdate(card.id, payload)`.
  - Nếu `card.assigneeId` hiện tại không còn trong `members`, giữ an toàn giá trị select là `""` (không crash).
- **`CardItem.jsx`, `SortableCard.jsx`, `ListColumn.jsx`:**
  - `CardItem.jsx` giữ nguyên tính thuần hiển thị (không import `dnd-kit`, không gọi API), giữ nguyên icon `GripVertical`, `cursor-pointer`, `hover:bg-slate-50` và `cursor-grabbing` khi `isOverlay === true`.
  - `CardItem` nhận thêm prop `assignee = null`.
  - Bổ sung vùng metadata gọn ở chân thẻ (chỉ render khi có `card.dueDate` hoặc `assignee`):
    - **Badge hạn chót** (icon `Calendar` từ `lucide-react` + `dueMeta.label`):
      - `overdue`: `border-red-200 bg-red-50 text-red-700`
      - `soon`: `border-amber-200 bg-amber-50 text-amber-700`
      - `normal`: `border-slate-200 bg-slate-100 text-slate-600`
    - **Badge người phụ trách** (`title={assignee.fullName}`): vòng tròn nhỏ hiển thị `getInitials(assignee.fullName)` (`bg-indigo-100 text-indigo-700`) kèm tên gọn (`truncate max-w-28`).
  - `ListColumn.jsx` nhận thêm prop `membersById = {}`, tra cứu `assignee = card.assigneeId ? membersById[card.assigneeId] || null : null` và truyền qua `SortableCard` -> `CardItem`.

### 3.5. Tích hợp & Đồng bộ state trong `BoardDetailPage.jsx`
- Dùng `useAuth()` để lấy `user` hiện tại (`user?.id`) và `useNavigate()` để điều hướng khi tự rời bảng.
- Tải song song 3 API khi mở bảng: `boardApi.getBoardById(boardId)`, `listApi.getBoardLists(boardId)` và `memberApi.getBoardMembers(boardId)`.
- Tạo `membersById` bằng `useMemo` (map `member.userId -> member`) để truyền cho `ListColumn` và `DragOverlay` (`<CardItem card={activeCard} assignee={...} isOverlay />`).
- Trên header bảng: hiển thị badge vai trò của bản thân (`OWNER`/`MEMBER`) và nút `"Thành viên (${members.length})"` (kèm chuỗi avatar mini tối đa 3 người) để mở `BoardMembersModal`.
- **Đồng bộ state tức thì (không cần F5):**
  - `handleAddMember`: gọi `memberApi.addBoardMember`, cập nhật `members` qua `sortBoardMembers([...prev, added])`.
  - `handleUpdateMemberRole`: gọi `memberApi.updateBoardMemberRole`, cập nhật `members` qua `sortBoardMembers(...)`. Nếu `userId === user?.id`, đồng bộ luôn `setBoard((prev) => (prev ? { ...prev, myRole: updated.role } : prev))` để quyền giao diện đổi ngay lập tức.
  - `handleRemoveMember`: gọi `memberApi.removeBoardMember`:
    - Nếu `userId === user?.id` (tự rời bảng): đóng modal và gọi `navigate('/boards', { replace: true })`.
    - Nếu `OWNER` xóa thành viên khác: loại `userId` khỏi `members`, đồng thời chạy `updateLists(...)` đặt `assigneeId: null` cho mọi thẻ trong bảng đang có `card.assigneeId === userId` (và cập nhật `selectedCard` nếu đang mở) để giao diện khớp ngay với hành vi dọn `assignee_id` của Backend.

### 3.6. Trường hợp lỗi bắt buộc xử lý đúng
- **Mời email không tồn tại (`404`), email trùng đã ở trong bảng (`409`), email sai định dạng (`400`):** hiển thị thông báo lỗi ngay trong `BoardMembersModal`, không đóng modal và không làm hỏng danh sách hiện tại.
- **Thành viên `MEMBER` mở `BoardMembersModal`:** chỉ thấy danh sách thành viên và nút tự rời bảng; không thấy form mời, không đổi được vai trò và không thấy nút xóa người khác.
- **`OWNER` duy nhất:** select đổi vai trò và nút rời bảng của chính mình bị vô hiệu hóa kèm giải thích rõ ràng (Backend vẫn bảo vệ lớp thứ hai bằng `400`).
- **Thẻ đã quá hạn (`dueDate` trong quá khứ):** hiển thị badge màu đỏ trên `CardItem` và vẫn mở `CardModal` sửa tiêu đề/mô tả/người phụ trách lưu bình thường mà không bị chặn.
- **Kéo thả thẻ đã có `assigneeId` và `dueDate`:** sau khi kéo sang cột khác và tải lại trang (`F5`), cả vị trí mới lẫn `assigneeId`/`dueDate` vẫn giữ nguyên.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Build production sạch, không lỗi:**
   - Lệnh: `cd frontend && npm run build`
   - Đạt khi: `vite build` pass với exit code `0`, không lỗi import hay cảnh báo vỡ build.
2. **Kiểm tra End-to-End 2 tài khoản cùng làm việc trên 1 bảng (Backend `8080` + Frontend `5173` + PostgreSQL):**
   - Dùng 2 tài khoản `owner` và `member` (2 cửa sổ trình duyệt/profile hoặc đăng xuất đăng nhập luân phiên):
     1. `owner` tạo bảng -> mở nút `Thành viên (1)` -> xác minh `owner` là `OWNER` duy nhất (nút hạ quyền & rời bảng bị khóa).
     2. `owner` thử mời email không tồn tại -> thấy thông báo lỗi `404` ngay trong modal; mời email của `member` -> thấy `member` xuất hiện ngay ở danh sách (`Thành viên (2)`); thử mời lại email đó -> thấy thông báo `409`.
     3. `owner` mở `CardModal` trên 1 thẻ -> gán `assigneeId` cho `member` và đặt `dueDate` (1 thẻ quá hạn để kiểm tra màu đỏ, 1 thẻ tương lai) -> lưu thành công -> thấy badge người phụ trách + badge hạn chót hiện ngay trên `CardItem` và cả lúc kéo thẻ (`DragOverlay`) -> bấm **F5** vẫn giữ đúng.
     4. Đăng nhập bằng tài khoản `member` -> thấy bảng trong `/boards` với nhãn `MEMBER` (không có nút xóa bảng) -> mở bảng -> thấy cột/thẻ kèm badge giao việc & hạn chót -> kéo thẻ sang cột khác thành công -> mở `BoardMembersModal` xác minh chỉ thấy nút `Rời bảng` (không có form mời hay nút xóa `owner`).
     5. `owner` thăng quyền `member` lên `OWNER` -> `member` đổi vai trò thành công; sau đó `owner` hạ quyền `member` về `MEMBER` -> thành công.
     6. `owner` xóa `member` khỏi bảng qua `ConfirmDialog` -> thẻ đang giao cho `member` lập tức mất badge người phụ trách trên UI (không cần F5) -> kiểm tra phía `member` tải lại bảng bị chặn `403` và bảng biến mất khỏi `/boards`.
     7. Mời lại `member`, đăng nhập `member` bấm `Rời bảng` qua `ConfirmDialog` -> tự chuyển về `/boards` và không còn thấy bảng đó.
3. **Backend test không bị ảnh hưởng & đúng phạm vi file:**
   - Lệnh: `cd backend && ./mvnw test` vẫn pass `60/60`.
   - Kiểm tra `git status`: chỉ có đúng các file trong mục 2; không sửa `backend/` hay `docker-compose.yml`; không dùng `.ts`/`.tsx` hay `window.confirm`/`window.alert`; dọn sạch dữ liệu test thủ công khỏi PostgreSQL và cập nhật ngắn gọn trạng thái Mốc 5B vào `.agent/rules/PROJECT.md`.
