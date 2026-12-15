# IUDrive - Frontend

Giao diện website thuê xe (khách hàng + trang quản trị). Công nghệ: **React 19 + Vite + Tailwind CSS 4 + React Router + Recharts + lucide-react**.

## Chạy dự án

```bash
cd frontend
npm install
npm run dev      # http://localhost:5173
npm run build    # build production vào dist/
```

Cần Node.js 20 trở lên.

## Tài khoản dùng thử

| Vai trò | Email | Mật khẩu |
|---|---|---|
| Người thuê (Renter) | user@demo.com | user123 |
| Chủ xe (Owner) | owner@demo.com | owner123 |
| Quản trị | admin@iudrive.vn | admin123 |

## Tính năng

**Khách hàng:** trang chủ, tìm xe theo địa điểm/ngày/loại xe, danh sách xe có bộ lọc (hãng, giá, số chỗ 4/7/16/29-30/45-50, nhiên liệu, hộp số, màu, tự lái/có tài xế), chi tiết xe, đặt xe (dịch vụ thêm, mã giảm giá, thanh toán giả lập), so sánh tối đa 3 xe, yêu thích, đánh giá, hồ sơ, lịch sử đơn thuê (hủy đơn), FAQ, liên hệ, giới thiệu.

**Quản trị (`/admin`):** tổng quan + biểu đồ, quản lý xe (thêm/sửa/xóa), đơn thuê (duyệt, bắt đầu, hoàn thành, hủy, phân công tài xế), khách hàng (khóa/mở khóa), tài xế, mã giảm giá.

**Chung:** Light/Dark mode, song ngữ Việt/Anh, responsive, validate form.

## Cấu trúc

```
src/
  components/   component dùng chung (CarCard, CarImage, Navbar, ui/...)
  context/      Theme, I18n, Toast, Store (dữ liệu), Auth
  data/         constants (hãng, màu, trạng thái...), seed (dữ liệu mẫu), content (FAQ...)
  layouts/      PublicLayout, AdminLayout
  lib/          format (tiền, ngày), pricing (tính giá, mã giảm giá)
  pages/        các trang khách; pages/admin cho quản trị, pages/owner cho chủ xe
  services/     http.js (gọi API), api.js (một hàm cho mỗi endpoint), demo.js (chế độ demo)
```

## Nối với Backend Spring Boot

Frontend đã nối với backend: mọi dữ liệu xe, đơn thuê, mã giảm giá và tài khoản đều lấy từ API `/api/...` của Spring Boot và lưu trong MySQL.

- `src/services/http.js` gọi API (gửi kèm cookie đăng nhập), `src/services/api.js` có một hàm cho mỗi endpoint.
- `AuthContext` giữ người đang đăng nhập, `StoreContext` tải dữ liệu theo vai trò (người thuê, chủ xe, admin).
- `vite.config.js` chuyển tiếp `/api` sang `http://localhost:8080`, nên khi dev không bị lỗi CORS.
- Tài xế, đánh giá, yêu thích và so sánh xe vẫn lưu trong `localStorage` vì backend chưa có API cho các phần này.

Cách chạy cả database và backend: xem `README.md` ở thư mục gốc. Danh sách API thực tế cũng nằm ở đó.

Nếu không kết nối được backend (ví dụ bản trên Netlify), web tự chuyển sang **chế độ demo**: `src/services/demo.js` trả lời các API ngay trong trình duyệt, dùng dữ liệu chụp từ database thật (`src/services/demo-data.json`).

## Ghi chú

- Ảnh xe nằm ở `public/cars/` (c1.jpg đến c24.jpg), lấy từ Wikimedia Commons (CC BY-SA 4.0 / CC0), nguồn tác giả ở `src/data/imageCredits.json` và trang `/credits`. Ảnh chỉ mang tính minh họa. Muốn đổi ảnh, thay file cùng tên hoặc sửa cột `image` của bảng `cars` trong database. Xe không có ảnh sẽ hiện hình vẽ SVG (`CarImage.jsx`).
- Nếu dùng lại ảnh khi nộp bài, giữ trang Nguồn ảnh để đúng yêu cầu ghi tác giả của giấy phép CC BY-SA.
- Song ngữ: dùng `t('Tiếng Việt', 'English')` và `l({ vi, en })` từ `useI18n()`.
- Nút "Đặt lại dữ liệu mẫu" ở trang tổng quan admin khôi phục các phần lưu trong trình duyệt (tài xế, đánh giá, yêu thích, so sánh). Ở chế độ demo, xóa dữ liệu trang web trong trình duyệt để khôi phục toàn bộ dữ liệu demo.
