# SPEC4A: Mốc 4A — Giao diện React (Vite + Tailwind CSS + Lucide), Xác thực & CRUD Bảng/Cột/Thẻ

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Khởi tạo ứng dụng Frontend bằng **React (Vite) + JavaScript + Tailwind CSS + `lucide-react`** trong thư mục `frontend/`, chạy trên cổng `5173` (khớp CORS của Backend).
- Xây dựng lớp gọi API tập trung trong `frontend/src/api/` dùng chung 1 Axios client tự gắn `Authorization: Bearer <token>`, chuẩn hóa lỗi từ `ErrorResponse` của Backend và tự xử lý khi nhận `401`.
- Triển khai đầy đủ 4 màn hình kết nối dữ liệu thật từ Backend (`http://localhost:8080`):
  - `/login` — Đăng nhập.
  - `/register` — Đăng ký tài khoản mới.
  - `/boards` — Danh sách bảng, tạo bảng, sửa tiêu đề/mô tả, xóa bảng (chỉ hiện nút xóa khi `myRole === 'OWNER'`).
  - `/boards/:boardId` — Chi tiết bảng Kanban: hiển thị các cột và thẻ đúng thứ tự `position`, tạo/đổi tên/xóa cột, tạo/xem/sửa/xóa thẻ (dạng modal).
- Dùng `ConfirmDialog` tự viết cho mọi thao tác xóa (không dùng `window.confirm`), tách component gọn (`ListColumn`, `CardItem`, `CardModal`) để sẵn sàng gắn `dnd-kit` ở Mốc 4B.

### KHÔNG làm trong mốc này
- KHÔNG cài đặt hay tích hợp `dnd-kit`, KHÔNG làm kéo thả thẻ/cột và chưa gọi `PATCH /api/cards/{cardId}/move` (để sang Mốc 4B).
- KHÔNG dùng TypeScript (chỉ dùng `.js` / `.jsx`).
- KHÔNG dùng `window.confirm` hay `window.alert`.
- KHÔNG làm giao diện mời thành viên, gán `assigneeId`, hạn chót `dueDate`, WebSocket, dark mode, tìm kiếm hay lọc thẻ.
- KHÔNG chỉnh sửa bất kỳ file nào trong `backend/` hoặc `docker-compose.yml`.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Tạo mới
- `frontend/package.json`
- `frontend/package-lock.json`
- `frontend/.gitignore`
- `frontend/.env.example`
- `frontend/index.html`
- `frontend/vite.config.js`
- `frontend/src/index.css`
- `frontend/src/main.jsx`
- `frontend/src/App.jsx`
- `frontend/src/api/client.js`
- `frontend/src/api/authApi.js`
- `frontend/src/api/boardApi.js`
- `frontend/src/api/listApi.js`
- `frontend/src/api/cardApi.js`
- `frontend/src/context/AuthContext.jsx`
- `frontend/src/components/ProtectedRoute.jsx`
- `frontend/src/components/Navbar.jsx`
- `frontend/src/components/ConfirmDialog.jsx`
- `frontend/src/components/ListColumn.jsx`
- `frontend/src/components/CardItem.jsx`
- `frontend/src/components/CardModal.jsx`
- `frontend/src/pages/LoginPage.jsx`
- `frontend/src/pages/RegisterPage.jsx`
- `frontend/src/pages/BoardsPage.jsx`
- `frontend/src/pages/BoardDetailPage.jsx`

### Chỉnh sửa
- `.agent/rules/PROJECT.md` (chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 4A sau khi toàn bộ tiêu chí nghiệm thu đạt)

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Cấu hình Vite, Tailwind CSS & Icon (`frontend/`)
- Dependencies chính trong `frontend/package.json`:
  - `react`, `react-dom`, `react-router-dom`, `axios`, `lucide-react`
  - DevDependencies: `vite`, `@vitejs/plugin-react`, `tailwindcss`, `@tailwindcss/vite`
- `vite.config.js`: khai báo plugin `react()` và `tailwindcss()`, cấu hình `server: { port: 5173, strictPort: true }`.
- `src/index.css`: `@import "tailwindcss";` (Tailwind v4 không dùng `tailwind.config.js` hay `postcss.config.js`).
- `.env.example`: khai báo `VITE_API_BASE_URL=http://localhost:8080`.
- `.gitignore`: bỏ qua `node_modules`, `dist`, `.env`, `.env.local`.

### 3.2. Lớp API tập trung (`src/api/`)
- `client.js`:
  - Tạo Axios instance với `baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'`, header `Content-Type: application/json`.
  - Lưu trữ token qua `localStorage` với khóa thống nhất `taskboard_token` (tạo helper `getToken`, `setToken`, `clearToken`).
  - **Request interceptor:** nếu có token thì tự gắn `config.headers.Authorization = 'Bearer ' + token`.
  - **Response interceptor:**
    - Khi nhận `401`: **nếu request KHÔNG phải `/api/auth/login` hoặc `/api/auth/register`**, tự động xóa token và kích hoạt callback `onUnauthorized` (đăng ký từ `AuthContext`) để đưa người dùng về `/login` mà không gây vòng lặp reload khi nhập sai mật khẩu.
    - Chuẩn hóa lỗi trả về theo đối tượng `{ status, message, fieldErrors }` đọc trực tiếp từ `ErrorResponse` của Backend; nếu không kết nối được server (lỗi mạng), trả `{ status: 0, message: 'Không thể kết nối tới máy chủ', fieldErrors: {} }`.
- Các file API chỉ gọi qua `client.js`, tuyệt đối không gọi `fetch`/`axios` trực tiếp trong component:
  - `authApi.js`: `register(data)`, `login(data)`, `getMe()`
  - `boardApi.js`: `getBoards()`, `getBoardById(boardId)`, `createBoard(data)`, `updateBoard(boardId, data)`, `deleteBoard(boardId)`
  - `listApi.js`: `getBoardLists(boardId)`, `createList(boardId, data)`, `updateList(listId, data)`, `deleteList(listId)`
  - `cardApi.js`: `createCard(listId, data)`, `getCardById(cardId)`, `updateCard(cardId, data)`, `deleteCard(cardId)`

### 3.3. Xác thực & Điều hướng (`AuthContext`, `ProtectedRoute`, `App.jsx`)
- `AuthContext.jsx`:
  - Giữ state `user`, `isAuthenticated`, `isInitializing`.
  - Khi app khởi chạy: nếu có token trong `localStorage`, gọi `authApi.getMe()` để xác thực lại phiên; nếu lỗi (`401`/hết hạn) thì xóa token và đặt `user = null`.
  - Cung cấp `login(credentials)`, `register(payload)`, `logout()`.
  - Đăng ký handler `onUnauthorized` với `client.js` để xóa state `user` ngay khi phiên hết hạn.
- `App.jsx`:
  - Route công khai: `/login`, `/register` (nếu đã đăng nhập tự chuyển hướng về `/boards`).
  - Route bảo vệ qua `ProtectedRoute`: `/boards`, `/boards/:boardId`.
  - Route `/` và `*` chuyển hướng về `/boards` (hoặc `/login` nếu chưa đăng nhập).

### 3.4. Giao diện, `ConfirmDialog` & Luồng màn hình
- **Phong cách thống nhất:** nền sáng `bg-slate-50`, màu nhấn `indigo-600` (hover `indigo-700`), hành động xóa màu `red-600`, thẻ trắng có viền mảnh `border-slate-200`, bo góc đồng nhất `rounded-lg`/`rounded-xl`, dùng icon từ `lucide-react` (ví dụ `Plus`, `Pencil`, `Trash2`, `X`, `LogOut`, `ArrowLeft`, `AlignLeft`, `LayoutGrid`, `AlertTriangle`), nút bấm có trạng thái `disabled` rõ ràng khi đang gửi request.
- **`ConfirmDialog.jsx`:**
  - Props: `isOpen`, `title`, `message`, `confirmLabel` (mặc định `"Xóa"`), `cancelLabel` (mặc định `"Hủy"`), `isLoading`, `onConfirm`, `onCancel`.
  - Hiển thị overlay mờ giữa màn hình, hỗ trợ đóng bằng phím `Escape` hoặc bấm nền ngoài (khi `isLoading` là `false`), khóa 2 nút khi đang xóa (`isLoading === true`).
  - Dùng lại đồng nhất cho xóa bảng (`BoardsPage`), xóa cột (`ListColumn`/`BoardDetailPage`) và xóa thẻ (`CardModal`).
- **`LoginPage` & `RegisterPage`:**
  - Form nhập liệu rõ ràng, hiển thị thông báo lỗi tổng (`message`) và lỗi theo từng trường (`fieldErrors.email`, `fieldErrors.password`, `fieldErrors.fullName`) trả về từ Backend.
  - Có link chuyển qua lại giữa Đăng nhập và Đăng ký.
- **`Navbar`:** hiển thị logo/tên dự án kèm icon `LayoutGrid` (link về `/boards`), `user.fullName` và nút `Đăng xuất` (icon `LogOut`).
- **`BoardsPage` (`/boards`):**
  - Form tạo bảng mới (tiêu đề bắt buộc, mô tả tùy chọn).
  - Lưới danh sách bảng của người dùng: hiển thị tiêu đề, mô tả ngắn, nhãn vai trò (`OWNER`/`MEMBER`), bấm vào để mở `/boards/:boardId`.
  - Hỗ trợ sửa tiêu đề/mô tả bảng (icon `Pencil`) và nút xóa bảng (icon `Trash2`, mở `ConfirmDialog`; **chỉ hiển thị nút xóa khi `board.myRole === 'OWNER'`**).
  - Có trạng thái loading, trạng thái rỗng ("Chưa có bảng nào") và banner báo lỗi.
- **`BoardDetailPage` (`/boards/:boardId`):**
  - Tải song song `boardApi.getBoardById(boardId)` và `listApi.getBoardLists(boardId)`.
  - Header hiển thị nút quay lại `/boards` (icon `ArrowLeft`), tiêu đề và mô tả bảng.
  - Vùng Kanban cuộn ngang (`overflow-x-auto`) hiển thị các `ListColumn` và một khung "+ Thêm cột mới" ở cuối hàng.
  - **`ListColumn.jsx`:**
    - Hiển thị tiêu đề cột (cho phép đổi tên trực tiếp hoặc bấm icon `Pencil`), badge số lượng thẻ, nút xóa cột (icon `Trash2`, mở `ConfirmDialog`).
    - Render danh sách `CardItem` (sắp xếp theo thứ tự từ API).
    - Form ngắn ở đáy cột để thêm thẻ mới (tiêu đề bắt buộc).
  - **`CardItem.jsx`:**
    - Component hiển thị gọn 1 thẻ (tiêu đề + icon `AlignLeft` nhỏ khi có mô tả), bấm vào mở `CardModal`. Không trộn logic gọi API bên trong `CardItem`.
  - **`CardModal.jsx`:**
    - Mở khi bấm vào thẻ, cho phép xem và cập nhật `title`, `description` (gọi `PUT /api/cards/{cardId}`), hoặc xóa thẻ (`DELETE /api/cards/{cardId}` qua `ConfirmDialog`).
    - Đóng bằng nút `X`, phím `Escape` hoặc bấm nền ngoài (trừ khi đang gửi request). Cập nhật lại state cột/thẻ ngay sau khi API thành công.

### 3.5. Trường hợp lỗi bắt buộc xử lý đúng
- **Chưa đăng nhập truy cập `/boards` hoặc `/boards/1`:** tự chuyển hướng sang `/login`.
- **Token hết hạn / bị xóa / sửa bậy trong `localStorage`:** khi gọi API nhận `401`, xóa token và chuyển về `/login`, không treo màn hình trắng.
- **Đăng nhập sai mật khẩu / đăng ký trùng email (`409`) / dữ liệu sai (`400`):** hiển thị rõ thông báo lỗi tiếng Việt từ Backend ngay trên form, **không reload trang**.
- **Truy cập `/boards/999999` (`404`) hoặc bảng của người khác (`403`):** hiển thị màn hình thông báo lỗi rõ ràng kèm nút "Quay lại danh sách bảng", không crash React.
- **Tạo/sửa/xóa thất bại do lỗi mạng hoặc lỗi validation:** hiển thị thông báo lỗi cho người dùng, đóng hoặc giữ modal phù hợp và mở lại trạng thái nút bấm (`isSubmitting = false`).

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Cài đặt và build production không lỗi:**
   - Lệnh: `cd frontend && npm install && npm run build`
   - Đạt khi: `vite build` kết thúc với exit code `0`, tạo thư mục `frontend/dist/`, không có lỗi import `lucide-react` hay lỗi Tailwind CSS.
2. **Dev server khởi chạy đúng cổng `5173`:**
   - Lệnh: `cd frontend && npm run dev`
   - Đạt khi: truy cập `http://localhost:5173` trả HTTP `200`, không có lỗi runtime trong console.
3. **Kiểm tra tích hợp thật với Backend (`http://localhost:8080` + PostgreSQL đang chạy):**
   - Khởi chạy DB (`docker compose up -d`), Backend (`cd backend && ./mvnw spring-boot:run`) và Frontend (`cd frontend && npm run dev`).
   - Xác minh trọn luồng End-to-End:
     1. Truy cập `/boards` khi chưa đăng nhập -> tự chuyển về `/login`.
     2. Đăng ký tài khoản mới -> tự vào `/boards`, thấy tên user trên `Navbar`; thử đăng xuất rồi đăng nhập sai mật khẩu -> hiện thông báo `401` mà không reload trang; đăng nhập đúng -> vào `/boards`.
     3. Tạo bảng, sửa tiêu đề/mô tả bảng -> tải lại trang (F5) dữ liệu vẫn còn đúng.
     4. Mở chi tiết bảng -> tạo 2 cột (`Todo`, `Doing`), đổi tên 1 cột, tạo thẻ trong cột, bấm mở `CardModal` sửa tiêu đề/mô tả -> F5 tải lại trang mọi dữ liệu vẫn khớp PostgreSQL.
     5. Xóa thẻ, xóa cột, xóa bảng qua `ConfirmDialog` (không bật `window.confirm`) -> dữ liệu biến mất cả trên UI lẫn sau khi F5.
     6. Thử mở `/boards/999999` -> hiện thông báo lỗi `404` và nút quay lại `/boards`, không crash.
     7. Sửa token trong `localStorage` thành giá trị sai rồi tải lại trang -> tự xóa token và đưa về `/login`.
4. **Backend test không bị ảnh hưởng & đúng phạm vi file:**
   - Lệnh: `cd backend && ./mvnw test` vẫn pass `52/52`.
   - Kiểm tra `git status`: không có file nào tạo/sửa ngoài mục 2, không có file `.ts`/`.tsx`, không dùng `window.confirm`/`window.alert`, chưa cài `dnd-kit`, `.agent/rules/PROJECT.md` được cập nhật ngắn gọn trạng thái Mốc 4A.