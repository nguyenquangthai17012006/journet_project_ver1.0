# Journet

<p align="center">
  <img src="main/res/drawable/journet_logo.png" alt="Journet logo" width="180">
</p>

**Journet** là ứng dụng mạng xã hội dành cho mobile, được xây dựng bằng Kotlin, Jetpack Compose và Python qua Chaquopy. Dự án mô phỏng trải nghiệm kết nối cộng đồng, chia sẻ bài viết, khám phá nội dung du lịch, trao đổi tin nhắn và quản lý hồ sơ cá nhân trong một giao diện Android thống nhất.

> **Trạng thái dự án:** phiên bản nguyên mẫu/prototype. Hầu hết dữ liệu hiện đang là dữ liệu mẫu hoặc được lưu trên thiết bị. Cơ sở dữ liệu, máy chủ và xác thực người dùng cho môi trường production chưa được tích hợp đầy đủ.

## Tính năng nổi bật

### Bảng tin

- Xem bài viết gợi ý và bài viết từ tài khoản đang theo dõi.
- Đăng trạng thái kèm văn bản hoặc hình ảnh.
- Thích, lưu, chia sẻ và bình luận trên bài viết.
- Xem lại bài viết chi tiết kèm cửa sổ bình luận kiểu liquid glass.
- Sắp xếp bình luận theo lựa chọn phù hợp nhất, mới nhất, cũ nhất hoặc nhiều lượt thích.

### Cộng đồng và nhóm

- Khám phá các nhóm du lịch, ẩm thực và chủ đề cộng đồng.
- Lọc cộng đồng theo danh mục.
- Xem danh sách thành viên, quy tắc, bài viết và nội dung của từng nhóm.
- Tham gia hoặc rời nhóm.
- Ẩn bài viết, thích bài viết và tạo bài mới trong nhóm.

### Tin nhắn

- Quản lý cuộc trò chuyện cá nhân và nhóm.
- Lọc tin nhắn tất cả, chưa đọc, bạn bè và nhóm.
- Hiển thị tin chưa đọc, trạng thái trực tuyến và lịch sử tin nhắn.
- Ghim, tắt thông báo, đánh dấu đã đọc hoặc xóa cuộc trò chuyện.
- Xem nhanh cuộc trò chuyện bằng cửa sổ xem trước.

### Tìm kiếm

- Tìm tài khoản, cộng đồng và cuộc trò chuyện.
- Hỗ trợ tìm kiếm không dấu tiếng Việt.
- Lưu lịch sử tìm kiếm trên thiết bị.
- Theo dõi hoặc bỏ theo dõi tài khoản mẫu.
- Gợi ý nhanh các nhóm, bạn bè và địa điểm phổ biến.

### Cá nhân và menu

- Xem và chỉnh sửa hồ sơ cá nhân.
- Quản lý cài đặt chủ đề sáng/tối.
- Theo dõi các mục đã lưu và hoạt động.
- Quản lý thời gian sử dụng ứng dụng.
- Truy cập thông báo, trợ giúp, giới thiệu và gửi góp ý.

## Kiến trúc kỹ thuật

Journet áp dụng mô hình UI-ViewModel và sử dụng JavaScript Object Notation (JSON) làm định dạng trao đổi dữ liệu giữa Kotlin và Python.

```text
Jetpack Compose UI
        ↓
Kotlin ViewModel / Screen
        ↓
Chaquopy Python bridge
        ↓
Python feature modules
        ↓
In-memory data / local app storage
```

Kotlin chịu trách nhiệm chủ yếu cho giao diện, điều hướng, animation và trạng thái UI. Một số logic nghiệp vụ được triển khai bằng Python để phát triển nhanh các backend mẫu:

- `chat_backend.py`: dữ liệu và hành động của tin nhắn.
- `community_backend.py`: cộng đồng, nhóm, thành viên và bài viết.
- `conversation_backend.py`: hội thoại và tin nhắn.
- `search_backend.py`: tìm kiếm, lịch sử và danh sách theo dõi.
- `post_detail_backend.py`: bài viết, bình luận, hàng đợi tác vụ và trạng thái gửi.
- `notifications_backend.py`: dữ liệu và trạng thái thông báo.
- `menu_backend.py`: tùy chọn giao diện, thống kê sử dụng và cài đặt.

## Công nghệ sử dụng

- **Ngôn ngữ:** Kotlin và Python
- **Nền tảng:** Android
- **UI:** Jetpack Compose và Material 3
- **Điều hướng:** Navigation Compose
- **Kiến trúc:** MVVM với ViewModel
- **Python trên Android:** Chaquopy
- **Build hệ thống:** Gradle Kotlin DSL
- **Quản lý dependency:** Gradle Version Catalog
- **Thư viện Compose:** Material Icons, Foundation và Compose Activity
- **Hình ảnh:** Coil
- **Networking:** Retrofit

## Cấu trúc thư mục

```text
.
├── main/
│   ├── AndroidManifest.xml
│   ├── java/com/journet/app/
│   │   ├── *Screen.kt          # Giao diện và bố cục từng màn hình
│   │   ├── *Model.kt           # ViewModel và state của tính năng
│   │   ├── ui/theme/           # Màu sắc, kiểu chữ và theme
│   │   └── MainActivity.kt     # Điểm khởi chạy và cấu trúc điều hướng
│   ├── python/                 # Các module Chaquopy/Python
│   ├── res/                    # Hình ảnh, icon, drawable và tài nguyên Android
│   └── keepRules/              # Quy tắc giữ mã khi đóng gói tối ưu
├── test/java/                  # Unit test chạy trên JVM
├── androidTest/java/           # Instrumented test chạy trên Android
├── gradle/
│   ├── wrapper/                # Gradle wrapper
│   └── libs.versions.toml      # Phiên bản dependency tập trung
├── build.gradle.kts            # Cấu hình module Android và dependency
├── settings.gradle.kts         # Cấu hình dự án và repository
├── gradle.properties           # Thiết lập Gradle
└── local.properties             # Đường dẫn Android SDK của máy cục bộ
```

## Yêu cầu môi trường

- Android Studio bản mới hỗ trợ Jetpack Compose.
- Android SDK Platform 37.
- JDK tương thích Gradle Wrapper.
- Thiết bị Android API 24 trở lên hoặc máy giả lập tương ứng.
- Kết nối internet nếu chạy tính năng hình ảnh hoặc module sử dụng tài nguyên từ mạng.

## Cài đặt và chạy dự án

### Cách 1: Android Studio

1. Clone repository:

   ```bash
   git clone https://github.com/nguyenquangthai17012006/journet_project_ver1.0.git
   ```

2. Mở thư mục dự án bằng Android Studio.
3. Chờ Gradle đồng bộ dependency.
4. Chọn máy ảo hoặc thiết bị Android.
5. Nhấn **Run** để biên dịch và khởi chạy ứng dụng.

### Cách 2: Gradle CLI

Trên Linux/macOS:

```bash
./gradlew assembleDebug
```

Trên Windows:

```bat
gradlew.bat assembleDebug
```

APK debug sau khi build có thể nằm trong thư mục:

```text
build/outputs/apk/debug/
```

## Chạy kiểm thử

Chạy unit test local:

```bash
./gradlew test
```

Chạy kiểm thử kết nối Android nếu thiết bị đã được kết nối:

```bash
./gradlew connectedAndroidTest
```

## Hướng phát triển tiếp

Các phần có thể được hoàn thiện để chuyển dự án thành sản phẩm thực tế:

- Tích hợp REST API hoặc GraphQL.
- Thay thế dữ liệu mẫu bằng PostgreSQL, Firebase hoặc backend riêng.
- Thêm đăng ký và đăng nhập bằng JWT, OAuth hoặc Firebase Authentication.
- Thêm realtime chat bằng WebSocket hoặc Firebase Realtime Database.
- Bổ sung Room Database để lưu dữ liệu ngoại tuyến.
- Tách source thành nhiều Gradle module theo tính năng.
- Viết unit test, integration test và UI test đầy đủ.
- Thêm hạ tầng CI/CD bằng GitHub Actions.
- Xóa dữ liệu mẫu và hình ảnh từ dịch vụ bên thứ ba.
- Thêm crash reporting và analytics có kiểm soát quyền riêng tư.
- Cấu hình release signing và quy trình phát hành Google Play.

## Dữ liệu và quyền riêng tư

Dữ liệu hiện tại chủ yếu được cung cấp để minh họa giao diện và tương tác mẫu. Một số module lưu trạng thái tạm thời trong bộ nhớ hoặc trong thư mục riêng của ứng dụng.

Trước khi phát hành công khai:

- Không lưu khóa API hoặc bí mật trong source code.
- Quản lý dữ liệu người dùng theo chính sách bảo mật rõ ràng.
- Thêm cơ chế quyền truy cập camera, thư viện và thông báo phù hợp.
- Kiểm tra và loại bỏ dữ liệu cá nhân không cần thiết khỏi repository.
- Không commit `local.properties`, APK, thư mục build hoặc tệp sinh ra.

## Đóng góp

Contributions are welcome.

1. Tạo branch riêng cho thay đổi.
2. Giữ commit tập trung vào một mục tiêu.
3. Tuân thủ định dạng Kotlin và quy ước đặt tên hiện có.
4. Chạy build/test liên quan trước khi tạo Pull Request.
5. Không commit file sinh ra, cấu hình SDK máy local hoặc bí mật.

## Giấy phép

Repository hiện chưa khai báo giấy phép. Không thể sử dụng, sao chép hoặc phân phối dự án ngoài mục đích cá nhân/trình diễn trừ khi tác giả cung cấp quyền rõ ràng.

## Tác giả

- **Nguyễn Quang Thái**
- GitHub: [@nguyenquangthai17012006](https://github.com/nguyenquangthai17012006)
