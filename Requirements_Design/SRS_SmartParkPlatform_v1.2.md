TÀI LIỆU ĐẶC TẢ NGHIỆP VỤ

DỰ ÁN: SMART PARK PLATFORM (ĐỒ ÁN MÔN HỌC)

Thông tin kiểm soát

Thông tin lịch sử

PHẦN 1: GIỚI THIỆU

1.1 MỤC ĐÍCH TÀI LIỆU

Tài liệu này được lập ra để đặc tả các yêu cầu phần mềm cho hệ thống
SMART PARK PLATFORM (Nền tảng quản lý khu vui chơi thông minh). Tài liệu
sẽ giúp nhóm sinh viên phát triển nắm rõ các chức năng cần làm, cấu trúc
cơ sở dữ liệu và luồng đi của dữ liệu từ Frontend đến Backend. Đây là
tài liệu dùng để báo cáo tiến độ đồ án và làm cơ sở để code các chức
năng.

1.2 PHẠM VI TÀI LIỆU

Hệ thống bao gồm các module chính được chia theo kiến trúc domain như
sau:

1.3 TỔNG QUAN ỨNG DỤNG

Ứng dụng được thiết kế dạng Web Application và chia làm các dịch vụ
(domain). Các công nghệ em sử dụng cho đồ án này bao gồm:

Backend: Spring Boot (Java) dùng để viết API xử lý logic.

Database: MySQL dùng để lưu trữ dữ liệu chính (thông tin người dùng, vé,
trò chơi).

Cache: Redis dùng để lưu session đăng nhập và cache lại các dữ liệu ít
thay đổi (như danh sách trò chơi) để tải nhanh hơn.

Frontend: ReactJS dùng để làm giao diện web cho khách hàng và admin.

Công nghệ tích hợp: Kafka KRaft nhận sự kiện từ Transactional Outbox;
dịch vụ Email gửi xác nhận đặt vé và thanh toán; PayOS hỗ trợ QR động
và webhook đã xác minh chữ ký; Gemini API được tích hợp qua AI Integration Service để
tạo forecast và chatbot. Khóa API phải được lưu bằng biến môi
trường/secret manager, không đưa xuống Frontend.

Hình 1.1. Kiến trúc triển khai tổng thể Smart Park Platform

1.4 THUẬT NGỮ VIẾT TẮT

PHẦN 2: YÊU CẦU TỔNG THỂ

2.1 SƠ ĐỒ QUAN HỆ ĐỐI TƯỢNG (ERD cơ bản)

Hình 2.1. Sơ đồ quan hệ dữ liệu ERD tổng quát

2.2 SƠ ĐỒ USE CASE

Hình 2.2. Sơ đồ Use Case tổng quát

2.3 SƠ ĐỒ LUỒNG

Hình 2.3a. Sơ đồ luồng dữ liệu DFD mức 0

Hình 2.3b. Sơ đồ luồng dữ liệu DFD mức 1

2.4 SƠ ĐỒ CHUYỂN TRẠNG THÁI

Hình 2.4. Sơ đồ chuyển trạng thái đơn hàng, thanh toán và vé

Trạng thái vé: DRAFT -\> PENDING_PAYMENT -\> PAID -\> ISSUED -\> USED
-\> EXPIRED/CANCELLED. Trạng thái giao dịch QR: CREATED -\> QR_GENERATED
-\> PENDING -\> SUCCESS/FAILED/EXPIRED -\> REFUNDED (nếu có).

2.5 PHÂN QUYỀN

2.5.1 Phân quyền chức năng

Khách hàng (Customer): Đăng nhập, xem trò chơi, đặt vé, thanh toán QR,
xem trạng thái giao dịch, nhận email xác nhận, xem forecast công khai và
sử dụng chatbot hỗ trợ.

Nhân viên (Employee): Kiểm soát vé tại cổng, Báo cáo sự cố (Incident),
Check thiết bị (Maintenance).

Admin (Quản trị viên): Quản lý tài khoản, phân quyền, trò chơi, mẫu
email, cấu hình thanh toán, cấu hình AI, duyệt dữ liệu dùng cho chatbot,
xem forecast, báo cáo và nhật ký tích hợp.

2.5.2 Phân quyền dữ liệu

Nhân viên chi nhánh nào thì chỉ xem được dữ liệu (vé, trò chơi) của chi
nhánh đó. Admin xem được toàn bộ.

2.6 SITE MAP

Hình 2.6. Site map hệ thống Smart Park

PHẦN 3: CHỨC NĂNG

Danh sách chức năng và đặc tả

3.1. Chức năng Đặt vé trực tuyến (Thuộc Booking & Order Domain)

3.1.1. Đặc tả Use Case

3.1.2. Sơ đồ luồng chi tiết

Hình 3.1. Sơ đồ tuần tự đặt vé, thanh toán QR và gửi email

3.1.3. Giao diện

\[Mockup giao diện trang giỏ hàng và chọn vé\]

3.1.4. Mô tả chi tiết (Các biến trong code)

3.2. Chức năng Quản lý trò chơi (Thuộc Ride Domain)

3.2.1. Đặc tả Use Case

3.2.4. Mô tả chi tiết (Các biến trong code)

3.3. Chức năng Gửi email xác nhận (Thuộc Notification Domain)

3.3.1. Đặc tả Use Case

3.3.2. Dữ liệu chính

3.4. Chức năng Thanh toán qua mã QR (Thuộc Payment & Integration Domain)

3.4.1. Đặc tả Use Case

3.4.2. Dữ liệu chính

3.5. Chức năng Gemini Forecast (Thuộc AI Integration & Forecast Domain)

3.5.1. Đặc tả Use Case

Hình 3.5. Luồng tích hợp Gemini API cho Forecast và Chatbot

3.5.2. Dữ liệu chính

3.6. Chức năng Chatbot hỗ trợ khách hàng (Thuộc AI Integration & Chatbot
Domain)

3.6.1. Đặc tả Use Case

3.6.2. Dữ liệu chính

3.7. Yêu cầu phi chức năng cho tích hợp mới

Bảo mật: Gemini API key, SMTP credential và payment secret chỉ nằm ở
Backend, được cấu hình bằng environment variable hoặc secret manager;
tuyệt đối không commit vào Git và không trả về Frontend.

Thanh toán PayOS: webhook phải xác minh chữ ký, timestamp, amount,
currency, orderCode; xử lý idempotent; ghi audit; sử dụng HTTPS; không
tin trạng thái do Frontend gửi lên.

Dữ liệu cá nhân: chỉ gửi dữ liệu tối thiểu tới Gemini; ẩn email, số điện
thoại, token và thông tin thanh toán; có chính sách lưu/xóa hội thoại.

Độ tin cậy: Email và sự kiện Kafka có retry, dead-letter queue và cơ chế
gửi lại; trạng thái thanh toán cập nhật trong transaction và có job đối
soát.

AI an toàn: Forecast và chatbot phải validate schema/output, có
guardrail, hiển thị giới hạn của dự báo và fallback khi Gemini API lỗi.

Hiệu năng: Chatbot FAQ phổ biến được cache; timeout gọi
Gemini/payment/email phải cấu hình; dùng circuit breaker và rate limit.

Quan sát hệ thống: Ghi metric tỷ lệ gửi email thành công, thanh toán
thành công, latency Gemini, token usage, lỗi webhook và tỷ lệ chatbot
chuyển sang nhân viên.

Thông báo thanh toán QR: "Đã tạo mã QR. Vui lòng thanh toán trước
{expiresAt}."; "Thanh toán thành công"; "Mã QR đã hết hạn".

Thông báo email: "Email xác nhận đã được gửi"; khi lỗi tạm thời không
báo đặt vé thất bại mà hiển thị "Vé đã tạo, email đang được gửi lại".

Thông báo AI: "Kết quả forecast chỉ mang tính tham khảo"; chatbot hiển
thị nút "Liên hệ nhân viên" khi độ tin cậy thấp.

PHẦN 4: CÁC COMPONENT, THÔNG BÁO, CẢNH BÁO

Component Lỗi nhập liệu: "Vui lòng nhập đầy đủ thông tin bắt buộc!" (Màu
đỏ, hiển thị dưới ô input trên React).

Component Thành công: "Thêm mới dữ liệu thành công!" (Hiển thị dạng
Toast Notification góc phải màn hình).

Cảnh báo hệ thống: "Không thể kết nối đến cơ sở dữ liệu. Vui lòng liên
hệ Admin!" (Dùng khi Spring Boot trả về lỗi 500).

PHẦN 5: LINK ISSUE

Các task cho đồ án này được nhóm em quản lý trên Github Projects /
Trello:

Task API Đặt vé: https://github.com/doan-sinhvien/smart-park/issues/1

Task Thiết kế DB: https://github.com/doan-sinhvien/smart-park/issues/2

Task Cấu hình Kafka KRaft & Outbox:
https://github.com/doan-sinhvien/smart-park/issues/3

Task Gemini Chatbot & Knowledge Base: \[Cập nhật đường dẫn issue thực
tế\]

Task Gemini Forecast Service: \[Cập nhật đường dẫn issue thực tế\]

Task PayOS QR & Webhook: \[Cập nhật đường dẫn issue thực tế\]

Task Email Notification & Template: \[Cập nhật đường dẫn issue thực tế\]
