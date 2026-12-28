# SPEC2: Mốc 2 — Đăng ký, Đăng nhập, JWT & Xử lý lỗi tập trung

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Tạo `User` entity và `UserRepository` khớp chính xác bảng `users` trong `V1__init_schema.sql` (vẫn giữ `spring.jpa.hibernate.ddl-auto=validate`).
- Xây dựng cơ chế xử lý lỗi tập trung (`@RestControllerAdvice`) trả về JSON đúng chuẩn trong `project-rules.md`: `{ "timestamp", "status", "error", "message", "fieldErrors" }`.
- Cấu hình Spring Security chế độ Stateless (`SessionCreationPolicy.STATELESS`), mã hóa mật khẩu bằng `BCryptPasswordEncoder`, xác thực bằng **JWT Access Token** và cấu hình CORS cho `http://localhost:5173`.
- Triển khai 3 API:
  - `POST /api/auth/register` — đăng ký tài khoản mới.
  - `POST /api/auth/login` — đăng nhập lấy JWT Access Token.
  - `GET /api/auth/me` — endpoint có bảo vệ, trả thông tin người dùng hiện tại để kiểm chứng JWT và hành vi chặn `401`.
- Viết unit test cho JWT và integration test cho toàn bộ luồng đăng ký, đăng nhập, validate và từ chối truy cập khi chưa đăng nhập.

### KHÔNG làm trong mốc này
- KHÔNG tạo Entity/Repository/Service/Controller cho `boards`, `board_members`, `lists`, `cards` (để sang Mốc 3).
- KHÔNG làm Refresh Token, đăng xuất blacklist, quên mật khẩu, gửi email xác thực hay OAuth2.
- KHÔNG tạo file migration Flyway mới và KHÔNG sửa `V1__init_schema.sql`.
- KHÔNG tạo bất kỳ file nào trong `frontend/`.
- KHÔNG dùng `@Data` trên Entity, KHÔNG dùng `@Autowired` trên field, KHÔNG trả Entity trực tiếp ra API, KHÔNG dùng H2 hay đổi `ddl-auto`.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Chỉnh sửa
- `backend/pom.xml` (thêm thư viện JJWT 0.12.6 và `spring-security-test`)
- `backend/src/main/resources/application.yml` (thêm cấu hình `app.jwt.*` và `app.cors.allowed-origins`)
- `backend/src/main/java/com/taskboard/TaskboardApplication.java` (thêm `@ConfigurationPropertiesScan`)
- `rules/PROJECT.md` (chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 2 sau khi toàn bộ tiêu chí nghiệm thu đạt)

### Tạo mới
- `backend/src/main/java/com/taskboard/user/User.java`
- `backend/src/main/java/com/taskboard/user/UserRepository.java`
- `backend/src/main/java/com/taskboard/common/exception/ErrorResponse.java`
- `backend/src/main/java/com/taskboard/common/exception/ConflictException.java`
- `backend/src/main/java/com/taskboard/common/exception/UnauthorizedException.java`
- `backend/src/main/java/com/taskboard/common/exception/GlobalExceptionHandler.java`
- `backend/src/main/java/com/taskboard/security/JwtProperties.java`
- `backend/src/main/java/com/taskboard/security/JwtService.java`
- `backend/src/main/java/com/taskboard/security/CustomUserDetails.java`
- `backend/src/main/java/com/taskboard/security/CustomUserDetailsService.java`
- `backend/src/main/java/com/taskboard/security/JwtAuthenticationFilter.java`
- `backend/src/main/java/com/taskboard/security/RestAuthenticationEntryPoint.java`
- `backend/src/main/java/com/taskboard/security/SecurityConfig.java`
- `backend/src/main/java/com/taskboard/auth/dto/RegisterRequest.java`
- `backend/src/main/java/com/taskboard/auth/dto/LoginRequest.java`
- `backend/src/main/java/com/taskboard/auth/dto/UserResponse.java`
- `backend/src/main/java/com/taskboard/auth/dto/AuthResponse.java`
- `backend/src/main/java/com/taskboard/auth/AuthService.java`
- `backend/src/main/java/com/taskboard/auth/AuthController.java`
- `backend/src/test/java/com/taskboard/security/JwtServiceTest.java`
- `backend/src/test/java/com/taskboard/auth/AuthIntegrationTest.java`

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Dependencies & Cấu hình
- Thêm vào `backend/pom.xml`:
  - `io.jsonwebtoken:jjwt-api:0.12.6`
  - `io.jsonwebtoken:jjwt-impl:0.12.6` (`scope: runtime`)
  - `io.jsonwebtoken:jjwt-jackson:0.12.6` (`scope: runtime`)
  - `org.springframework.security:spring-security-test` (`scope: test`)
- Thêm vào `application.yml` (giữ nguyên cấu hình datasource, Flyway và `ddl-auto: validate`):
  - `app.jwt.secret: ${JWT_SECRET:dev-taskboard-jwt-secret-key-at-least-32-bytes}`
  - `app.jwt.expiration-ms: ${JWT_EXPIRATION_MS:86400000}` (24 giờ)
  - `app.cors.allowed-origins: ${CORS_ALLOWED_ORIGINS:http://localhost:5173}`

### 3.2. Entity & Repository (`user/`)
- `User.java`:
  - Dùng `@Entity`, `@Table(name = "users")`, `@Getter`, `@Setter`, `@NoArgsConstructor` (không dùng `@Data`).
  - Các trường khớp `V1__init_schema.sql`:
    - `id` (`Long`, `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`)
    - `email` (`String`, `nullable = false`, `unique = true`, `length = 255`)
    - `passwordHash` (`String`, `@Column(name = "password_hash", nullable = false, length = 255)`)
    - `fullName` (`String`, `@Column(name = "full_name", nullable = false, length = 100)`)
    - `createdAt` (`Instant`, `@Column(name = "created_at", nullable = false, updatable = false)`)
    - `updatedAt` (`Instant`, `@Column(name = "updated_at", nullable = false)`)
  - Dùng `@PrePersist` / `@PreUpdate` để tự gán `createdAt` và `updatedAt` bằng `Instant.now()`.
- `UserRepository.java`: kế thừa `JpaRepository<User, Long>`, có `Optional<User> findByEmail(String email)` và `boolean existsByEmail(String email)`.

### 3.3. Bảo mật, JWT & CORS (`security/`)
- `JwtProperties`: Java `record` với `@ConfigurationProperties(prefix = "app.jwt")`.
- `JwtService`:
  - Ký token bằng HMAC-SHA256 (`Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))`). Kiểm tra độ dài key tối thiểu `32` bytes khi khởi tạo (fail-fast nếu cấu hình secret yếu).
  - Payload: `subject` = `user.email`, claim `uid` = `user.id`, `issuedAt`, `expiration` = `now + expirationMs`.
  - Cung cấp các hàm: `generateToken(User user)`, `extractEmail(String token)`, `isTokenValid(String token, UserDetails userDetails)`, `getExpirationSeconds()`.
- `CustomUserDetails`: cài đặt `UserDetails`, lưu `id`, `email`, `passwordHash`, `fullName`.
- `CustomUserDetailsService`: truy vấn `UserRepository.findByEmail(email)`.
- `JwtAuthenticationFilter` (`OncePerRequestFilter`):
  - Đọc header `Authorization`. Nếu không có hoặc không bắt đầu bằng `"Bearer "`, bỏ qua cho filter kế tiếp xử lý.
  - Nếu có token: parse và xác thực chữ ký/hạn dùng. Hợp lệ thì nạp `CustomUserDetails` và gán `UsernamePasswordAuthenticationToken` vào `SecurityContextHolder`.
  - Nếu token sai định dạng, sai chữ ký, hết hạn hoặc user không còn tồn tại: **không ném lỗi 500**, xóa sạch `SecurityContextHolder` và để `RestAuthenticationEntryPoint` trả `401`.
- `RestAuthenticationEntryPoint`: trả mã `401` kèm JSON đúng cấu trúc `ErrorResponse` (`status: 401`, `error: "Unauthorized"`, `fieldErrors: {}`).
- `SecurityConfig`:
  - Tắt CSRF, bật `SessionCreationPolicy.STATELESS`, gắn `RestAuthenticationEntryPoint`.
  - CORS: chỉ cho phép `app.cors.allowed-origins` (mặc định `http://localhost:5173`), methods `GET, POST, PUT, PATCH, DELETE, OPTIONS`, headers `Authorization, Content-Type`, `allowCredentials(true)`. Không mở wildcard `*` kèm credentials.
  - Quyền truy cập: `permitAll()` cho `POST /api/auth/register`, `POST /api/auth/login` và `OPTIONS /**`; mọi request còn lại `.authenticated()`.
  - Khai báo bean `PasswordEncoder` (`BCryptPasswordEncoder`) và `AuthenticationManager`.

### 3.4. DTO, Service & Controller (`auth/`)
- Tất cả DTO dùng Java `record`:
  - `RegisterRequest`: `@NotBlank @Email @Size(max = 255) String email`, `@NotBlank @Size(min = 8, max = 72) String password`, `@NotBlank @Size(min = 2, max = 100) String fullName`.
  - `LoginRequest`: `@NotBlank @Email String email`, `@NotBlank String password`.
  - `UserResponse`: `Long id`, `String email`, `String fullName`, `Instant createdAt` (**tuyệt đối không có `passwordHash`**).
  - `AuthResponse`: `String accessToken`, `String tokenType` (`"Bearer"`), `long expiresIn` (tính bằng giây), `UserResponse user`.
- Luồng xử lý `AuthService` (dùng constructor injection):
  - **Đăng ký (`register`):** chuẩn hóa `email = request.email().trim().toLowerCase(Locale.ROOT)` và `fullName = request.fullName().trim()`. Kiểm tra `existsByEmail` -> nếu trùng ném `ConflictException`. Mã hóa mật khẩu bằng `BCryptPasswordEncoder`, lưu `User`, tạo JWT, trả `AuthResponse`.
  - **Đăng nhập (`login`):** chuẩn hóa email, tìm user và đối chiếu mật khẩu bằng `passwordEncoder.matches(...)`. Sai email hoặc sai mật khẩu đều ném `UnauthorizedException("Email hoặc mật khẩu không đúng")`. Đúng thì tạo JWT và trả `AuthResponse`.
  - **Lấy thông tin hiện tại (`getCurrentUser`):** tìm theo `principal.getId()`, trả `UserResponse`.
- `AuthController` (`/api/auth`):
  - `POST /api/auth/register` -> `201 Created` + `AuthResponse`.
  - `POST /api/auth/login` -> `200 OK` + `AuthResponse`.
  - `GET /api/auth/me` -> `200 OK` + `UserResponse` (lấy user từ `@AuthenticationPrincipal CustomUserDetails`).

### 3.5. Xử lý lỗi tập trung (`common/exception/`)
- `ErrorResponse`: Java `record(Instant timestamp, int status, String error, String message, Map<String, String> fieldErrors)`.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) xử lý:
  - `MethodArgumentNotValidException` -> `400 Bad Request`, điền đầy đủ cặp `field -> message` vào `fieldErrors`.
  - `HttpMessageNotReadableException` -> `400 Bad Request` (JSON sai cú pháp).
  - `ConflictException` và `DataIntegrityViolationException` -> `409 Conflict` (ví dụ trùng email).
  - `UnauthorizedException`, `BadCredentialsException`, `AuthenticationException` -> `401 Unauthorized`.
  - `Exception` còn lại -> `500 Internal Server Error` với thông báo chung, không lộ stack trace hay thông tin nhạy cảm.

### 3.6. Trường hợp lỗi bắt buộc xử lý đúng
- **Chưa đăng nhập gọi endpoint bảo vệ (`GET /api/auth/me`):** trả `401` (không phải `403`, không redirect trang login HTML), đúng định dạng `ErrorResponse`.
- **Token sai định dạng / sai chữ ký / hết hạn:** trả `401` đúng định dạng `ErrorResponse`.
- **Đăng ký trùng email (kể cả khác chữ hoa/thường như `User@Test.com` vs `user@test.com`):** trả `409`.
- **Dữ liệu đầu vào không hợp lệ (email sai định dạng, mật khẩu < 8 ký tự, bỏ trống `fullName`):** trả `400` kèm `fieldErrors`.
- **Sai mật khẩu hoặc email không tồn tại khi đăng nhập:** cùng trả `401` với thông báo chung, không tiết lộ email có tồn tại hay không.
- **Không lộ mật khẩu:** không log mật khẩu gốc hoặc `passwordHash`, không trả `passwordHash` trong bất kỳ response nào.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Build & toàn bộ unit/integration test đều pass (với PostgreSQL đang chạy):**
   - Lệnh: `docker compose up -d && cd backend && ./mvnw test` (Windows: `mvnw.cmd test`)
   - Đạt khi: `BUILD SUCCESS`, pass cả `TaskboardApplicationTests`, `JwtServiceTest` (ký/đọc/từ chối token sai chữ ký & hết hạn) và `AuthIntegrationTest` (đủ các case 201, 200, 400, 401, 409, mật khẩu lưu dạng BCrypt trong DB, rollback sạch bằng `@Transactional` không để lại dữ liệu rác).
2. **Gọi API khi chưa đăng nhập bị từ chối bằng `401` chuẩn JSON:**
   - Khởi chạy app: `cd backend && ./mvnw spring-boot:run`
   - Lệnh: `curl -i http://localhost:8080/api/auth/me`
   - Đạt khi: HTTP `401 Unauthorized`, body JSON có đủ 5 khóa `timestamp`, `status`, `error`, `message`, `fieldErrors`.
3. **Đăng ký thành công, mã hóa BCrypt và chặn trùng email:**
   - Lệnh:
     ```bash
     curl -i -X POST http://localhost:8080/api/auth/register \
       -H "Content-Type: application/json" \
       -d '{"email":"alice@example.com","password":"Password123","fullName":"Alice Nguyen"}'
     ```
   - Đạt khi: lần 1 trả `201 Created` có `accessToken`, `tokenType: "Bearer"`, `user` không chứa `passwordHash`; gọi lặp lại trả `409 Conflict`; kiểm tra trong DB thấy `password_hash` bắt đầu bằng `$2a$` hoặc `$2b$` (`docker exec taskboard-postgres psql -U taskboard -d taskboard -c "SELECT id, email, left(password_hash, 4) FROM users WHERE email = 'alice@example.com';"`).
4. **Đăng nhập và truy cập endpoint bảo vệ bằng JWT:**
   - Lệnh: gọi `POST /api/auth/login` với tài khoản vừa tạo -> lấy `accessToken` -> gọi `GET /api/auth/me` kèm header `-H "Authorization: Bearer <token>"`.
   - Đạt khi: login trả `200 OK` kèm token mới; `/api/auth/me` trả `200 OK` đúng thông tin Alice; gọi `/api/auth/me` với `-H "Authorization: Bearer invalid.token.here"` trả `401`.
5. **Kiểm tra CORS & Validate lỗi đầu vào:**
   - Lệnh: gửi `POST /api/auth/register` với `{"email":"sai-email","password":"123","fullName":""}` -> trả `400` có `fieldErrors` cho 3 trường.
   - Lệnh preflight CORS:
     ```bash
     curl -i -X OPTIONS http://localhost:8080/api/auth/login \
       -H "Origin: http://localhost:5173" \
       -H "Access-Control-Request-Method: POST"
     ```
   - Đạt khi: trả `200` có header `Access-Control-Allow-Origin: http://localhost:5173`.
6. **Tuân thủ phạm vi và quy tắc:**
   - Không có file nào được tạo/sửa ngoài mục 2; `ddl-auto` vẫn là `validate`; không dùng `@Data` trên `User`, không dùng `@Autowired` trên field; sau khi test thủ công xóa tài khoản `alice@example.com` thử nghiệm nếu cần và cập nhật ngắn gọn trạng thái Mốc 2 trong `rules/PROJECT.md`.