# Coding Convention

Quy ước viết code Java và JavaFX (MVC) cho dự án Food Order Delivery System.

## 1. Đặt tên (Naming)

* **Package:** chữ thường, không dấu gạch dưới (`com.fooddelivery.model.order`).
* **Class / Interface:** `PascalCase` (`MenuItem`, `OrderService`). Interface đặt tiền tố `I` nếu cần phân biệt (`IPaymentGateway`).
* **Method / Variable:** `camelCase` (`calculateTotal()`, `deliveryAddress`).
* **Constant:** `UPPER_SNAKE_CASE` (`MAX_QUANTITY`, `DEFAULT_CURRENCY`).
* **File FXML:** `PascalCase` kết thúc bằng `View.fxml` (`AuthView.fxml`, `CartCheckoutView.fxml`).
* **Controller:** trùng tên với View, kết thúc bằng `Controller.java` (`AuthController.java`).

## 2. Quy tắc MVC & JavaFX

* **Model (`model/`):** Không import bất kỳ class giao diện nào (`javafx.scene.*`, `Alert`, `Stage`). Chỉ chứa dữ liệu và logic nghiệp vụ.
* **View (`resources/.../view/`):** Chỉ thiết kế bố cục bằng FXML và định dạng bằng CSS. Khai báo đầy đủ `fx:controller`.
* **Controller (`controller/`):** Không viết logic tính toán phức tạp. Chỉ nhận sự kiện từ View, gọi `service`/`model` xử lý, bắt ngoại lệ và cập nhật lại giao diện.

## 3. Xử lý Ngoại lệ (Exception)

* Không nuốt lỗi (để trống khối `catch`).
* Các lỗi nghiệp vụ (giỏ hàng trống, số lượng âm, voucher hết hạn) phải ném Custom Exception nằm trong package `com.fooddelivery.exception`.
* Controller bắt Custom Exception và hiển thị thông báo cho người dùng qua `AlertHelper`.

## 4. Unit Test

* Mọi logic quan trọng trong `model/` và `service/` đều phải có Unit Test bằng JUnit 5 trong `src/test/java`.
* Tên hàm test theo dạng: `test<TenHam>_<TruongHop>_<KetQuaMongDoi>` (ví dụ: `testAddItem_NegativeQuantity_ShouldThrowException`).