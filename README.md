# Food Order Delivery System

Ứng dụng đặt và giao đồ ăn viết bằng Java, JavaFX (FXML), kiến trúc MVC, quản lý bằng Maven.

## Tính năng
- **Customer:** Đăng ký/đăng nhập, tìm nhà hàng, xem menu, quản lý giỏ hàng, đặt đơn, áp voucher, thanh toán, theo dõi đơn, đánh giá.
- **Restaurant Staff:** Quản lý menu, xử lý đơn hàng.
- **Driver:** Nhận và giao đơn.
- **Admin:** Quản lý người dùng và nhà hàng.

## Công nghệ
- Java 21 (tương thích Java 17)
- JavaFX 21 (FXML, CSS)
- SQLite (`sqlite-jdbc`)
- Apache Maven
- JUnit 5

## Cơ sở dữ liệu (SQLite)
- Ứng dụng tự động tạo file SQLite tại `data/fooddelivery.db` từ `src/main/resources/db/schema.sql` và nạp dữ liệu mẫu ở lần chạy đầu tiên.
- Các file `*.db`, thư mục `data/`, và `database.properties` đã được đưa vào `.gitignore` để không đẩy dữ liệu cục bộ lên GitHub.
- Để tùy chỉnh đường dẫn database cục bộ, copy `database.properties.example` thành `database.properties` và chỉnh `db.url` (hoặc truyền `-Dfooddelivery.db.url=jdbc:sqlite:...`).

## Cấu trúc thư mục
```text
designs/ # chứa các thiết kế hệ thống
│
docs/    # chứa các yêu cầu khi đi vào thiết kế
│  
src/
├── main/
│   ├── java/com/fooddelivery/
│   │   ├── MainApp.java
│   │   ├── model/         # user, restaurant, order, payment
│   │   ├── controller/
│   │   ├── service/
│   │   ├── exception/
│   │   └── util/
│   └── resources/com/fooddelivery/
│       ├── view/          # .fxml
│       ├── css/
│       └── images/
└── test/
    └── java/com/fooddelivery/
```

## Cài đặt & Chạy
Yêu cầu: JDK 21 (hoặc chỉnh `pom.xml` về JDK 17), Maven 3.8+.

```bash
git clone https://github.com/<username>/<repo-name>.git
cd <repo-name>
mvn clean javafx:run
```

## Tài khoản mẫu
Ở lần chạy đầu tiên, ứng dụng tạo sẵn 4 tài khoản (mật khẩu đều là `123456`):

| Vai trò | Username |
|:--|:--|
| Customer | `customer` |
| Restaurant Staff (nhà hàng `RES_1`) | `staff` |
| Driver | `driver` |
| Admin | `admin` |

Voucher mẫu: `WELCOME10`, `FREESHIP` (còn hạn) và `EXPIRED5` (đã hết hạn).

## Chạy Unit Test
```bash
mvn test
```

## Thành viên
| Họ và tên     | MSSV      |
|:--------------|:----------|
| Đào Huy Hoàng | 202400045 |
| Phạm Văn Sâm  | 202400114 |
| Nguyễn Khắc Duy | 202400100 |
| Nguyễn Đăng Cao Tuấn | 202400119 |