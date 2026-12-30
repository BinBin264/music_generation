# Music Generation

Ứng dụng web tạo nhạc bằng AI. Người dùng chọn kiểu nhạc, có thể tải lên một file MIDI làm gợi ý, và nhận về một bản nhạc piano mới dạng MIDI do mạng LSTM sinh ra.

Repo gồm toàn bộ hệ thống: giao diện web, backend, AI service và dữ liệu mẫu.

![Trang chủ](docs/screenshots/home.png)

## Tính năng

- Đăng ký, đăng nhập bằng JWT, phân quyền `USER` và `ADMIN`.
- Tạo nhạc theo 4 cách: đơn âm (monotone) hoặc đa âm (multitone), từ đầu hoặc từ file MIDI.
- Tạo nhạc chạy nền: gửi yêu cầu là nhận `jobId` ngay, giao diện tự theo dõi đến khi xong.
- Credit: user mới có 10 credit, mỗi bài tốn 1 credit, tạo lỗi thì được hoàn lại.
- Nghe, đổi tên và tải bài nhạc của mình.
- Thanh toán bằng QR chuyển khoản. Bài tự mở khi SePay báo tiền về, hoặc khi admin xác nhận.
- Trang admin để xem user, bài nhạc và xác nhận thanh toán.

## Giao diện

| Đăng nhập | Tạo nhạc |
|---|---|
| ![Đăng nhập](docs/screenshots/login.png) | ![Tạo nhạc](docs/screenshots/create-music.png) |

| Nhạc của tôi | Nghe nhạc |
|---|---|
| ![Nhạc của tôi](docs/screenshots/my-songs.png) | ![Nghe nhạc](docs/screenshots/listen.png) |

| Thanh toán | Quản trị |
|---|---|
| ![Thanh toán](docs/screenshots/payment.png) | ![Quản trị](docs/screenshots/admin.png) |

Ảnh chụp với dữ liệu demo, số tài khoản trong mã QR không phải tài khoản nhận tiền thật.

## Công nghệ

| Phần | Công nghệ |
|---|---|
| Frontend | HTML, CSS, JavaScript thuần, Bootstrap, Tone.js để phát MIDI |
| Backend | Java 17, Spring Boot 3.3, Spring Security, Spring Data JPA, MapStruct, Flyway |
| AI service | Python 3.11, FastAPI, TensorFlow/Keras, music21, pretty_midi |
| Database | MySQL 8 |
| Test | JUnit 5, MockMvc, Testcontainers |

## Cấu trúc repo

```text
music_generation/
  music_generation_fe/  Giao diện web
  music_generation_be/  Backend Spring Boot
  music_generation_ai/  AI service và các model đã huấn luyện
  music_generation_db/  File dump MySQL để tham khảo
  docs/screenshots/     Ảnh giao diện
```

## Kiến trúc hệ thống

```text
Trình duyệt ──HTTP + JWT──> Backend ──HTTP + X-API-Key──> AI service
                              │                              │
                              ▼                              ▼
                            MySQL                    results/*.midi
```

Trình duyệt chỉ nói chuyện với backend. AI service chỉ nhận request có `X-API-Key` đúng, nên không ai tạo nhạc được mà bỏ qua bước kiểm tra credit.

### Luồng tạo nhạc

```text
1. Frontend gửi POST /api/user/music-jobs kèm Idempotency-Key
2. Backend tạo job và trừ 1 credit trong cùng một transaction, trả jobId (202)
3. Worker lấy job cũ nhất trong bảng generation_jobs, chọn strategy theo loại nhạc và gọi AI service
4. Thành công: lưu bài nhạc, job chuyển sang SUCCEEDED
   Thất bại:   hoàn 1 credit, job chuyển sang FAILED
5. Frontend hỏi GET /api/user/music-jobs/{jobId} mỗi 3 giây đến khi xong
```

### Luồng thanh toán

```text
1. Trang thanh toán hiện mã QR với nội dung chuyển khoản MUSIC<id bài nhạc>
2. SePay nhận biến động số dư và gọi POST /api/payment/sepay-webhook
3. Backend kiểm tra API key, tìm bài theo nội dung và so số tiền với giá
4. Khớp thì bài được mở, trang thanh toán tự báo thành công
```

Giao dịch ghi sai nội dung sẽ không tự khớp, admin xác nhận bằng tay trong trang quản trị.

### Kiến trúc backend

Backend theo Layered Architecture, mỗi tầng chỉ gọi tầng bên dưới:

| Tầng | Package | Trách nhiệm |
|---|---|---|
| Controller | `controller` | Nhận request, kiểm tra định dạng, gọi service, trả response |
| Service | `service` | Nghiệp vụ và transaction, không biết tới request/response HTTP |
| Repository | `repository` | Đọc ghi database |
| Client | `client` | Giao tiếp với AI service và SePay |
| Worker | `worker` | Chạy job nền, đi vào service giống như controller |

Entity không được trả ra API, mọi response đều là DTO. Dependency được đưa vào qua constructor.

## Design pattern

Pattern chỉ được dùng khi có vấn đề cụ thể cần giải quyết.

| Pattern | Ở đâu | Giải quyết vấn đề gì | Nếu không dùng |
|---|---|---|---|
| Adapter | `AiMusicClient`, `HttpAiMusicClient` | Giấu URL, API key và định dạng request của AI service sau một interface | Chi tiết HTTP lan vào nghiệp vụ, test phải chạy model thật |
| Strategy | `MusicGenerationStrategy` và 4 lớp cài đặt trong `service/generation` | Mỗi cách tạo nhạc cần đầu vào khác nhau, nên mỗi cách là một lớp riêng | Worker chứa một khối `if/else` phải sửa mỗi khi thêm cách tạo mới |
| Factory | `MusicGenerationStrategyFactory` | Chọn strategy theo loại nhạc của job lúc chạy, và báo lỗi ngay khi khởi động nếu thiếu strategy | Worker phải biết mọi lớp strategy, thiếu một lớp thì đến lúc chạy job mới lộ |
| Facade | `GenerationJobServiceImpl.submit` | Gom kiểm tra đầu vào, tạo job và trừ credit vào một lời gọi | Controller phải tự điều phối, dễ trừ credit mà không có job |
| Repository | package `repository` | Tách truy vấn khỏi nghiệp vụ | SQL nằm rải rác trong service |
| DTO + Mapper | `dto`, `mapper` | Tách dữ liệu API khỏi bảng database | Lộ trường nội bộ như hash mật khẩu |
| Job queue | `GenerationJobQueue`, `GenerationWorker` | Một bài nhạc có thể mất hơn một phút để tạo | Request bị treo và timeout, restart là mất việc đang chờ |

Observer đã được cân nhắc nhưng không dùng, vì hiện chưa có việc phụ nào cần làm sau khi tạo xong.

## Các quyết định thiết kế

- **Không trừ credit hai lần:** mỗi lần bấm tạo có một `Idempotency-Key`, và database có ràng buộc unique theo user và key. Gửi lại cùng key sẽ nhận đúng job cũ.
- **Số dư không âm:** kiểm tra và trừ nằm trong cùng một câu `UPDATE ... WHERE balance >= ?`.
- **Hoàn đúng một lần:** job chỉ rời trạng thái `RUNNING` được một lần, và bảng `credit_transactions` chỉ cho phép một dòng `REFUND` cho mỗi job.
- **Queue bằng MySQL:** job được giữ lại khi restart mà không cần cài thêm message broker. Đổi lại, worker xử lý lần lượt từng bài.
- **Backend dừng giữa chừng:** job đang chạy dở được đánh dấu thất bại và hoàn credit sau 20 phút.
- **Chỉ tin server về thanh toán:** trình duyệt không thể tự đánh dấu bài là đã trả tiền, và webhook sai API key bị từ chối.
- **Tên bài tách khỏi tên file:** đổi tên bài không làm hỏng link tải.

## Các model AI

| Kiểu nhạc | Có MIDI | Model | Cách hoạt động |
|---|---|---|---|
| Monotone | Không / Có | `roll_model.keras` | Sinh từng nốt, viết tiếp một đoạn mở đầu cố định hoặc giai điệu trong file MIDI |
| Multitone | Không | `weights-improvement-592-0.3251-bigger.hdf5` | LSTM ba nhánh, dự đoán đồng thời nốt, vị trí và trường độ |
| Multitone | Có | `nhan_model.keras` | Sinh 100 nốt/hợp âm từ file MIDI rồi ghép lên bản gốc |

Model và dữ liệu đi kèm nằm trong `music_generation_ai/app/saved_model/`.

## Chạy local

Cần có: JDK 17 trở lên, Maven, Python 3.11, MySQL 8.

### 1. AI service (port 8000)

```bash
cd music_generation_ai
python -m venv .venv
source .venv/bin/activate        # Windows: .venv\Scripts\activate
pip install -r requirements.txt
cp .env.example .env
python main.py
```

| Biến trong `.env` | Ý nghĩa |
|---|---|
| `AI_API_KEY` | Khoá dùng chung với backend, tạo bằng `openssl rand -hex 32` |

Phải chạy từ đúng thư mục này vì code đọc model theo đường dẫn tương đối.

### 2. Backend (port 8181)

```bash
cd music_generation_be
cp .env.example .env
mvn clean package -DskipTests
java -jar target/PBL6_BE-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

Nếu quen dùng YAML, copy `application-local.yml.example` thành `application-local.yml` thay cho `.env`. Hai file dùng cùng tên biến, chỉ cần một trong hai.

| Biến | Bắt buộc | Ý nghĩa |
|---|---|---|
| `DB_PASSWORD` | Có | Mật khẩu MySQL |
| `JWT_SECRET` | Có | Khoá ký token, tạo bằng `openssl rand -hex 64` |
| `AI_API_KEY` | Có | Giống giá trị bên AI service |
| `DB_URL`, `DB_USERNAME` | Không | Mặc định là `localhost:3306/PBL6` và `root` |
| `AI_BASE_URL` | Không | Mặc định là `http://localhost:8000` |
| `BANK_ID`, `BANK_ACCOUNT` | Không | Tài khoản nhận tiền. Để trống thì trang thanh toán không hiện mã QR |
| `SEPAY_API_KEY` | Không | Khoá của webhook SePay. Để trống thì chỉ admin xác nhận được thanh toán |

Database và các bảng được tạo tự động khi khởi động. Database của phiên bản cũ được nâng cấp tự động, dữ liệu giữ nguyên.

Số credit tặng, giá mỗi bài và thời gian chờ AI nằm trong `application.properties` (`app.*`).

Để thanh toán tự động, tạo webhook trong [SePay](https://sepay.vn) với kiểu chứng thực API Key, trỏ tới `https://<tên miền>/api/payment/sepay-webhook`. Backend phải truy cập được từ Internet, khi chạy local có thể dùng một dịch vụ tunnel như ngrok.

### 3. Frontend (port 5500)

```bash
cd music_generation_fe
python -m http.server 5500
```

Mở `http://localhost:5500/Login.html`. Địa chỉ backend đang ghi cứng trong các file HTML và `js/`.

### Tạo tài khoản admin

Đăng ký một tài khoản bình thường rồi đổi quyền trong MySQL:

```sql
UPDATE users SET user_role = 'ADMIN' WHERE email = 'you@example.com';
```

## API

Trừ `/api/auth/**` và webhook, mọi request cần header `Authorization: Bearer <token>`.

| Method | Đường dẫn | Mô tả |
|---|---|---|
| POST | `/api/auth/register` | Đăng ký |
| POST | `/api/auth/login` | Đăng nhập, trả JWT |
| POST | `/api/user/music-jobs` | Tạo nhạc. Form: `categoryId` (1 monotone, 2 multitone), `file` tuỳ chọn. Header: `Idempotency-Key` |
| GET | `/api/user/music-jobs/{jobId}` | Trạng thái: `QUEUED`, `RUNNING`, `SUCCEEDED`, `FAILED` |
| POST | `/api/user/musics/create-music` | API phiên bản đầu: trả bài nhạc ngay, file có sau khi job chạy xong. Body: `composerUserName`, `categoryId` |
| GET | `/api/user/credits` | Số credit còn lại |
| GET | `/api/user/musics/my-musics` | Các bài nhạc của mình |
| GET | `/api/user/musics/{id}` | Chi tiết bài nhạc |
| PUT | `/api/user/musics/{id}/title` | Đổi tên bài |
| GET | `/api/user/musics/{id}/file` | Tải file MIDI của bài đã thanh toán |
| GET | `/api/user/musics/{id}/payment` | Số tiền, nội dung chuyển khoản và mã QR |
| GET | `/api/user/{email}` | Thông tin của chính mình |
| POST | `/api/payment/sepay-webhook` | SePay báo giao dịch. Header: `Authorization: Apikey <SEPAY_API_KEY>` |
| GET, POST, PUT, DELETE | `/api/admin/users/**` | Quản lý user |
| GET | `/api/admin/musics`, `/api/admin/musics/{id}` | Xem bài nhạc |
| PUT | `/api/admin/musics/{id}/purchased` | Xác nhận đã nhận chuyển khoản |

## Test

```bash
cd music_generation_be
mvn test -Dtest='!TechlearnApplicationTests'
```

Cần Docker đang chạy. Test gọi API trên một MySQL thật trong container, chỉ thay AI service bằng bản giả. Phạm vi gồm phân quyền, bấm tạo nhiều lần cùng lúc, hết credit, hoàn credit, webhook thanh toán, tải nhạc và nâng cấp database cũ.

`TechlearnApplicationTests` kiểm tra backend khởi động được với cấu hình thật, nên cần file `.env` và MySQL đang chạy.

## Giới hạn hiện tại

- Worker xử lý lần lượt từng bài, nhiều người tạo cùng lúc thì phải chờ.
- Đơn âm từ MIDI chỉ dùng được với file có các nốt mà model hỗ trợ.
- File nhạc nằm trên ổ đĩa của AI service, chưa có nơi lưu trữ riêng.
