# Food Order Delivery System

Ứng dụng đặt và giao đồ ăn viết bằng Java, JavaFX (FXML, CSS), thiết kế theo kiến trúc MVC kết hợp tầng Service và lưu trữ cục bộ bằng SQLite, quản lý dự án bằng Apache Maven.

## Tính năng chính

### Phân cấp người dùng (User Hierarchy)
Hệ thống xây dựng theo mô hình kế thừa hướng đối tượng:
- `User` (abstract)
  - `Customer`
  - `Driver`
  - `Admin`
  - `RestaurantStaff` (abstract)
    - `Manager`
    - `Staff`
    - `Chef`

### Chức năng theo vai trò
- **Customer** *(hỗ trợ tự đăng ký)*:
  - Đăng ký, đăng nhập; tìm kiếm nhà hàng theo tên, địa chỉ hoặc món ăn; xem thực đơn và đánh giá của nhà hàng.
  - Quản lý giỏ hàng **đa nhà hàng** (tự động tách thành từng đơn riêng cho mỗi nhà hàng khi thanh toán).
  - Áp dụng voucher giảm giá (mỗi khách hàng chỉ dùng mỗi mã 1 lần; khi đặt nhiều nhà hàng cùng lúc, voucher tự động áp vào đơn có tổng tiền cao nhất).
  - Thanh toán qua cổng thanh toán trực tuyến giả lập (`VNPay`, `MoMo E-Wallet`, `Visa / MasterCard`, `ZaloPay`) hoặc **Thanh toán khi nhận hàng (COD)**.
  - Theo dõi trạng thái đơn hàng tự động cập nhật và gửi đánh giá (1–5 sao kèm nhận xét) cho đơn đã giao (`DELIVERED`), tự động cập nhật điểm đánh giá trung bình của nhà hàng.
- **Manager** *(hỗ trợ tự đăng ký)*:
  - Tạo và quản lý một hoặc nhiều nhà hàng.
  - Quản lý trực tiếp thực đơn (thêm, sửa, xóa món, bật/tắt trạng thái còn món).
  - Phê duyệt hoặc từ chối các yêu cầu thay đổi thực đơn (`MenuChangeRequest`) do `Staff` và `Chef` gửi lên.
  - Quản lý nhân sự theo từng nhà hàng: tạo tài khoản `Staff` (`staff_<id>`) và `Chef` (`chef_<id>`) với mật khẩu mặc định `123456`, khóa/mở khóa, đặt lại mật khẩu về mặc định và xóa tài khoản.
  - Theo dõi danh sách đơn hàng của các nhà hàng mình quản lý.
- **Staff** *(do Manager cấp tài khoản)*:
  - Tiếp nhận đơn hàng mới để chuyển xuống bếp (`PENDING` / `CONFIRMED` → `PREPARING`) hoặc từ chối đơn chưa xử lý (`CANCELLED`).
  - Xác nhận món đã nấu xong và thông báo gọi tài xế (`COOKED` → `WAITING_FOR_DRIVER`).
  - Gửi yêu cầu thêm/sửa/xóa món trong thực đơn lên Manager phê duyệt.
- **Chef** *(do Manager cấp tài khoản)*:
  - Nhận danh sách đơn đang chuẩn bị do Staff chuyển xuống bếp.
  - Đánh dấu hoàn tất chế biến (`PREPARING` → `COOKED`) để Staff xác nhận và gọi tài xế.
  - Gửi yêu cầu thay đổi thực đơn lên Manager phê duyệt.
- **Driver** *(hỗ trợ tự đăng ký)*:
  - Bật/tắt trạng thái sẵn sàng nhận đơn (`Available`).
  - Nhận và giao tối đa **5 đơn hàng cùng lúc** (`WAITING_FOR_DRIVER` → `DELIVERING`); trạng thái sẵn sàng tự động tắt khi đạt giới hạn 5 đơn và tự bật lại sau khi hoàn tất 1 đơn.
  - Hoàn tất giao từng đơn (`DELIVERING` → `DELIVERED`), hiển thị số tiền cần thu hộ (COD) hoặc trạng thái đã thanh toán, xem lịch sử giao hàng.
- **Admin**:
  - Tìm kiếm, lọc tài khoản người dùng theo vai trò (`Customer`, `Manager`, `Staff`, `Chef`, `Driver`, `Admin`).
  - Khóa/mở khóa và xóa tài khoản người dùng (bảo vệ tài khoản Admin và ngăn xóa tài khoản đang có đơn hàng hoạt động).

### Giao diện & Trải nghiệm
- Giao diện hỗ trợ **Responsive Layout** (`ResponsiveManager`), tự động điều chỉnh bố cục theo 3 mức kích thước cửa sổ (`compact`, `medium`, `wide`) và sử dụng hộp thoại modal trong cửa sổ (`AlertHelper`) giúp tránh co/thu nhỏ cửa sổ bất thường.
- Tự động làm mới dữ liệu định kỳ (`ViewRefresher`) ở các màn hình theo dõi đơn, nhà hàng và tài xế.

## Luồng trạng thái đơn hàng

```text
PENDING (COD) / CONFIRMED (Online)
   ├──► CANCELLED            (Staff từ chối đơn mới)
   └──► PREPARING            (Staff tiếp nhận & chuyển bếp)
          └──► COOKED        (Chef hoàn tất chế biến)
                 └──► WAITING_FOR_DRIVER  (Staff xác nhận & gọi tài xế)
                        └──► DELIVERING   (Driver nhận đơn, tối đa 5 đơn/lần)
                               └──► DELIVERED  (Driver giao xong, Customer đánh giá)
```

## Công nghệ sử dụng
- **Java 21** (có thể chỉnh `pom.xml` về Java 17 nếu cần)
- **JavaFX 21.0.2** (`javafx-controls`, `javafx-fxml`, CSS)
- **SQLite** (`sqlite-jdbc` 3.46.1.3)
- **Apache Maven 3.8+** (`javafx-maven-plugin`)
- **JUnit 5** (5.10.2)

## Cơ sở dữ liệu (SQLite) & Dữ liệu mẫu

- Ứng dụng tự động khởi tạo file SQLite tại `data/fooddelivery.db` từ `src/main/resources/db/schema.sql` và nạp dữ liệu mẫu ở lần chạy đầu tiên khi database còn trống.
- Các file `*.db`, thư mục `data/` và file `database.properties` đã được đưa vào `.gitignore` để không đẩy dữ liệu cục bộ lên Git.
- Để tùy chỉnh đường dẫn database cục bộ, copy `database.properties.example` thành `database.properties` và chỉnh `db.url` (hoặc truyền JVM property `-Dfooddelivery.db.url=jdbc:sqlite:...`).
- Để đặt lại toàn bộ dữ liệu về mặc định, đóng ứng dụng, xóa file `data/fooddelivery.db` rồi chạy lại.

### Tài khoản mẫu (Mật khẩu mặc định: `123456`)

| Vai trò | Username | Mật khẩu | Ghi chú |
|:--------|:---------|:---------|:--------|
| Customer | `customer` | `123456` | Địa chỉ mặc định: `1 Dai Co Viet, Ha Noi` |
| Manager | `manager` | `123456` | Quản lý `Pho Ha Noi` và `Bun Cha Huong Lien`; dùng để tạo tài khoản `staff_<id>`, `chef_<id>` |
| Driver | `driver` | `123456` | Biển số: `29A-12345` |
| Admin | `admin` | `123456` | Quản trị tài khoản người dùng |

### Nhà hàng & Voucher mẫu
- **Nhà hàng:** `Pho Ha Noi` (`RES_1` — Phở bò, Phở gà, Quẩy), `Bun Cha Huong Lien` (`RES_2` — Bún chả, Nem rán, Trà đá).
- **Voucher:**
  - `WELCOME10`: giảm `10.000đ` (còn hạn)
  - `FREESHIP`: giảm `15.000đ` (còn hạn)
  - `EXPIRED5`: giảm `5.000đ` (đã hết hạn, dùng để kiểm thử báo lỗi)

## Cấu trúc thư mục

```text
designs/                         # Sơ đồ Use Case & Class Diagram cập nhật
docs/                            # Slide báo cáo, quy ước code & Git
src/
├── main/
│   ├── java/com/fooddelivery/
│   │   ├── MainApp.java
│   │   ├── controller/          # Auth, Customer, CartCheckout, OrderTracking, Staff, StaffManagement, Driver, Admin
│   │   ├── database/            # DatabaseManager, SqliteRepository
│   │   ├── exception/           # Các custom exception của hệ thống
│   │   ├── model/
│   │   │   ├── order/           # Cart, CartItem, Order, OrderItem, OrderStatus
│   │   │   ├── payment/         # Payment, PaymentStatus, IPaymentGateway, ExternalPaymentGateway, Voucher, Review
│   │   │   ├── restaurant/      # Restaurant, Menu, MenuItem, MenuChangeRequest
│   │   │   └── user/            # User, Customer, Driver, Admin, RestaurantStaff, Manager, Staff, Chef
│   │   ├── service/             # AppSession, DataStore, AuthService, CartService, MenuService, OrderService, StaffManagementService, AdminService
│   │   └── util/                # AlertHelper, FormatUtil, PasswordUtil, ResponsiveManager, SceneManager, StatusBadge, ViewRefresher
│   └── resources/
│       ├── com/fooddelivery/
│       │   ├── view/            # Các file giao diện .fxml
│       │   ├── css/             # style.css
│       │   └── images/
│       └── db/
│           └── schema.sql       # Cấu trúc bảng SQLite
└── test/
    └── java/com/fooddelivery/   # Unit test & workflow/persistence test (JUnit 5)
```

## Hướng dẫn cài đặt & Chạy

### Yêu cầu môi trường
- **JDK 21** (hoặc JDK 17 nếu cập nhật `maven.compiler.source` và `maven.compiler.target` trong `pom.xml`)
- **Apache Maven 3.8+**

### Cài đặt & Khởi chạy
```bash
git clone https://github.com/OOP-Project-176467/OOP-Food-Order-Delivery-System.git
cd OOP-Food-Order-Delivery-System
mvn clean javafx:run
```

### Hướng dẫn nhanh quy trình kiểm thử thủ công (End-to-End)
1. **Tạo nhân sự nhà hàng:** Đăng nhập bằng `manager` / `123456` → bấm **Manage Staff & Chefs** để tạo tài khoản `Staff` (`staff_<id>`) và `Chef` (`chef_<id>`) cho nhà hàng (mật khẩu mặc định `123456`).
2. **Đặt hàng:** Đăng xuất và đăng nhập bằng `customer` / `123456` → chọn món từ một hoặc nhiều nhà hàng → mở giỏ hàng, thử áp voucher `WELCOME10` hoặc `FREESHIP` → chọn thanh toán online hoặc COD và đặt đơn.
3. **Tiếp nhận đơn:** Đăng nhập bằng `staff_<id>` / `123456` → tiếp nhận đơn mới để gửi xuống bếp (`PREPARING`).
4. **Chế biến:** Đăng nhập bằng `chef_<id>` / `123456` → đánh dấu đơn đã nấu xong (`COOKED`).
5. **Gọi tài xế:** Quay lại tài khoản `staff_<id>` → xác nhận đơn đã nấu xong để chuyển sang chờ tài xế (`WAITING_FOR_DRIVER`).
6. **Giao hàng:** Đăng nhập bằng `driver` / `123456` → bật trạng thái **Available** → nhận đơn (`DELIVERING`) → bấm hoàn tất giao hàng (`DELIVERED`).
7. **Đánh giá:** Quay lại tài khoản `customer` → mở **Track Orders**, chọn đơn đã giao và gửi đánh giá sao.

### Chạy Unit Test
```bash
mvn test
```
*(Bộ test sử dụng SQLite in-memory / file tạm nên không làm thay đổi dữ liệu trong `data/fooddelivery.db`.)*

## Tài liệu & Thiết kế
- `designs/`: Sơ đồ Use Case (Admin, Customer, Driver, Restaurant Staff) và Class Diagram (User, Restaurant & Menu, Cart, Order, Payment, Exception).
- `docs/`: Slide báo cáo (`Slides - Phase 1.pptx`, `Final-Presentation.pptx`), quy ước lập trình (`coding_convention.md`) và quy ước Git (`git_convention.md`).

## Thành viên

| Họ và tên | MSSV |
|:----------|:-----|
| Đào Huy Hoàng | 202400045 |
| Phạm Văn Sâm | 202400114 |
| Nguyễn Khắc Duy | 202400100 |
| Nguyễn Đăng Cao Tuấn | 202400119 |
