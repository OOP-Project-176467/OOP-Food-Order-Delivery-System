# Git Convention

Quy ước sử dụng Git cho dự án Food Order Delivery System.

## 1. Quy tắc đặt tên Branch

Không push code trực tiếp lên `main` hoặc `develop`. Tạo nhánh mới từ `develop` theo định dạng:

`<type>/<mo-ta-ngan>`

Các loại `<type>`:
* `feature/` - Thêm tính năng mới (ví dụ: `feature/cart-management`, `feature/login-view`)
* `fix/` - Sửa lỗi (ví dụ: `fix/voucher-discount-calculation`)
* `refactor/` - Tối ưu code, không thay đổi logic (ví dụ: `refactor/order-service`)
* `docs/` - Cập nhật tài liệu, UML (ví dụ: `docs/class-diagram`)
* `test/` - Viết hoặc sửa Unit Test (ví dụ: `test/cart-unit-test`)

## 2. Quy tắc viết Commit Message

Sử dụng chuẩn Conventional Commits:

`<type>: <mo-ta-ngan-gon>`

Ví dụ:
* `feat: add Cart and CartItem model classes`
* `fix: handle negative quantity in Cart.addItem`
* `refactor: extract SceneManager for FXML switching`
* `test: add JUnit tests for Order.applyVoucher`
* `docs: update git convention in docs/`
* `chore: configure javafx-maven-plugin in pom.xml`

## 3. Quy trình làm việc (Workflow)

1. Cập nhật nhánh `develop` mới nhất trước khi làm:
   ```bash
   git checkout develop
   git pull origin develop
   ```
2. Tạo nhánh mới:
   ```bash
   git checkout -b feature/ten-tinh-nang
   ```
3. Code, chạy `mvn test` đảm bảo không lỗi, sau đó commit và push:
   ```bash
   git add .
   git commit -m "feat: mo ta thay doi"
   git push -u origin feature/ten-tinh-nang
   ```
4. Tạo Pull Request (PR) trên GitHub từ nhánh của bạn vào `develop`.
5. Ít nhất 1 thành viên khác review và approve trước khi merge.