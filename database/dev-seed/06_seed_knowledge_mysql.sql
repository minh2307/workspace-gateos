-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

INSERT INTO knowledge_categories (code, name, description, status)
SELECT code, name, description, 'ACTIVE'
FROM (
  SELECT 'DEV-KCAT-HOURS' AS code, 'Giờ mở cửa' AS name, 'Thông tin giờ mở cửa và khung giờ cao điểm' AS description UNION ALL
  SELECT 'DEV-KCAT-TICKETS', 'Giá vé và loại vé', 'Thông tin giá vé, vé trẻ em, vé VIP và vé gia đình' UNION ALL
  SELECT 'DEV-KCAT-PAYOS', 'Thanh toán PayOS', 'Thông tin thanh toán QR và PayOS' UNION ALL
  SELECT 'DEV-KCAT-POLICY', 'Hoàn hủy và chính sách', 'Chính sách hoàn tiền, dời ngày và hủy vé' UNION ALL
  SELECT 'DEV-KCAT-SAFETY', 'An toàn trò chơi', 'Quy định chiều cao, trang phục và an toàn' UNION ALL
  SELECT 'DEV-KCAT-CHECKIN', 'Check-in và hỗ trợ', 'Hướng dẫn vào cổng và liên hệ hỗ trợ' UNION ALL
  SELECT 'DEV-KCAT-FOOD', 'Đồ ăn và vật dụng', 'Quy định mang đồ ăn, xe đẩy và hành lý' UNION ALL
  SELECT 'DEV-KCAT-FAMILY', 'Khách gia đình', 'Hướng dẫn cho trẻ em và nhóm gia đình'
) seed
WHERE NOT EXISTS (SELECT 1 FROM knowledge_categories kc WHERE kc.code = seed.code);

INSERT INTO knowledge_articles (category_id, slug, title, content, keywords, audience, status)
SELECT kc.id, seed.slug, seed.title, seed.content, seed.keywords, 'ALL', 'ACTIVE'
FROM knowledge_categories kc
JOIN (
  SELECT 'DEV-KCAT-HOURS' AS category_code, 'dev-open-hours-city-parks' AS slug, 'Giờ mở cửa công viên SmartPark' AS title, 'Các công viên demo mở cửa từ 08:00 đến 22:00 tùy địa điểm. Khung 09:00-11:00 và 15:00-18:00 thường là giờ cao điểm. Khách nên đến sớm 30 phút để gửi xe và chuẩn bị check-in.' AS content, 'gio mo cua, cao diem, check-in som' AS keywords UNION ALL
  SELECT 'DEV-KCAT-TICKETS', 'dev-ticket-types-overview', 'Tổng quan các loại vé demo' , 'Bộ dữ liệu demo gồm vé ngày thường, cuối tuần, trẻ em, gia đình và VIP. Vé gia đình phù hợp nhóm 4 người, vé VIP ưu tiên lối nhanh ở một số trò chơi đông khách.' , 've ngay, ve cuoi tuan, ve vip, ve gia dinh' UNION ALL
  SELECT 'DEV-KCAT-TICKETS', 'dev-child-ticket-policy', 'Quy định vé trẻ em' , 'Vé trẻ em áp dụng cho khách nhỏ hơn ngưỡng chiều cao vận hành từng trò chơi. Một số trò cảm giác mạnh có yêu cầu tối thiểu 1.2m hoặc 1.35m.' , 've tre em, chieu cao toi thieu, ride safety' UNION ALL
  SELECT 'DEV-KCAT-TICKETS', 'dev-family-package-guide', 'Hướng dẫn sử dụng vé gia đình' , 'Gói vé gia đình giúp tiết kiệm chi phí cho nhóm có trẻ nhỏ. Khách nên xác nhận ngày đi, số lượng và khu vui chơi ưu tiên trước khi thanh toán.' , 've gia dinh, tiet kiem, dat ve' UNION ALL
  SELECT 'DEV-KCAT-PAYOS', 'dev-payos-checkout-guide', 'Thanh toán PayOS hoạt động như thế nào' , 'Sau khi checkout, hệ thống tạo thanh toán PayOS với trạng thái PENDING hoặc SUCCESS. Khi giao dịch thành công, vé mới được phát hành và có thể check-in tại cổng.' , 'payos, pending, success, qr' UNION ALL
  SELECT 'DEV-KCAT-PAYOS', 'dev-payos-timeout-guide', 'Xử lý thanh toán PayOS quá hạn' , 'Nếu link thanh toán hết hạn, đơn hàng giữ ở trạng thái chờ và khách có thể tạo lại giao dịch mới. Không nên check-in khi thanh toán chưa thành công.' , 'het han, pending, failed, thanh toan' UNION ALL
  SELECT 'DEV-KCAT-POLICY', 'dev-refund-cancel-policy', 'Chính sách hoàn và hủy vé' , 'Vé demo không dùng để vận hành thật, nhưng mô phỏng chính sách hoàn hoặc đổi ngày khi thanh toán đã thành công và còn trong thời hạn hỗ trợ. Vé đã check-in thường không đủ điều kiện hoàn.' , 'hoan, huy, doi ngay, refund' UNION ALL
  SELECT 'DEV-KCAT-SAFETY', 'dev-ride-safety-rules', 'Quy định an toàn trò chơi' , 'Khách phải tuân thủ hướng dẫn chiều cao, cân nặng và tình trạng sức khỏe trước khi tham gia. Nhân viên an toàn có quyền từ chối vận hành nếu điều kiện không đạt.' , 'an toan, chieu cao, suc khoe' UNION ALL
  SELECT 'DEV-KCAT-SAFETY', 'dev-what-to-wear-rides', 'Trang phục phù hợp khi tham gia trò chơi' , 'Khách nên mang giày chắc chắn, không cầm vật dụng lỏng lẻo khi lên tàu lượn hoặc trò tốc độ cao. Khu nước khuyến nghị mang dép chống trượt và quần áo thay.' , 'trang phuc, khu nuoc, tau luon' UNION ALL
  SELECT 'DEV-KCAT-CHECKIN', 'dev-checkin-gate-guide', 'Hướng dẫn check-in tại cổng' , 'Khách mở mã vé điện tử tại cổng, nhân viên hoặc máy quét sẽ ghi nhận check-in theo giờ. Nếu một vé đã dùng, hệ thống sẽ từ chối quét lại để tránh gian lận.' , 'check-in, cong vao, ma ve, scanner' UNION ALL
  SELECT 'DEV-KCAT-CHECKIN', 'dev-customer-support-guide', 'Khi nào cần liên hệ hỗ trợ khách hàng' , 'Khách liên hệ hỗ trợ khi mất mã vé, thanh toán thành công nhưng chưa nhận vé, hoặc cần xác nhận đơn hàng bị pending quá lâu. Bộ phận hỗ trợ ưu tiên xác minh order code và payment code.' , 'ho tro, order code, payment code' UNION ALL
  SELECT 'DEV-KCAT-FOOD', 'dev-food-and-belongings-policy', 'Quy định đồ ăn và vật dụng cá nhân' , 'Khách có thể mang nước cá nhân và đồ dùng thiết yếu, nhưng một số khu có thể hạn chế đồ ăn có mùi mạnh hoặc đồ thủy tinh để đảm bảo an toàn.' , 'do an, vat dung, hanh ly' UNION ALL
  SELECT 'DEV-KCAT-FOOD', 'dev-stroller-locker-guide', 'Xe đẩy và tủ gửi đồ' , 'Các công viên demo mô phỏng khu vực thuê xe đẩy và tủ khóa gần cổng. Khách gia đình nên nhận xe đẩy sớm vào cuối tuần để tránh hết chỗ.' , 'xe day, tu gui do, gia dinh' UNION ALL
  SELECT 'DEV-KCAT-FAMILY', 'dev-family-day-plan', 'Gợi ý lịch trình một ngày cho gia đình' , 'Gia đình có trẻ nhỏ nên ưu tiên khu nhẹ vào buổi sáng, nghỉ trưa tại khu ẩm thực và tham gia các trò nước vào đầu giờ chiều. Trò cảm giác mạnh nên để sau 15:00 khi trẻ đã nghỉ đủ.' , 'lich trinh, gia dinh, tre nho' UNION ALL
  SELECT 'DEV-KCAT-FAMILY', 'dev-kids-height-guide', 'Hướng dẫn chiều cao cho trẻ em' , 'Phụ huynh nên đo chiều cao trước khi chọn trò chơi. Những trò nhẹ thường không giới hạn hoặc giới hạn thấp, còn trò mạnh có yêu cầu tối thiểu rõ ràng.' , 'tre em, chieu cao, phu huynh'
) seed ON seed.category_code = kc.code
WHERE NOT EXISTS (SELECT 1 FROM knowledge_articles ka WHERE ka.slug = seed.slug);

INSERT INTO faq (category_id, question, answer, keywords, audience, status, sort_order)
SELECT kc.id, seed.question, seed.answer, seed.keywords, 'ALL', 'ACTIVE', seed.sort_order
FROM knowledge_categories kc
JOIN (
  SELECT 'DEV-KCAT-HOURS' AS category_code, 'Công viên mở cửa lúc mấy giờ?' AS question, 'Mỗi công viên có giờ mở cửa hơi khác nhau nhưng bộ dữ liệu demo đang dùng khung từ 08:00 đến 22:00 hoặc 21:30.' AS answer, 'gio mo cua' AS keywords, 10 AS sort_order UNION ALL
  SELECT 'DEV-KCAT-TICKETS', 'Vé cuối tuần có khác vé ngày thường không?' , 'Có. Vé cuối tuần cao hơn và được dùng để mô phỏng nhu cầu tăng vào Thứ Bảy và Chủ Nhật.' , 've cuoi tuan, gia ve', 20 UNION ALL
  SELECT 'DEV-KCAT-TICKETS', 'Vé VIP có quyền lợi gì?' , 'Vé VIP mô phỏng quyền ưu tiên tại một số hàng chờ và thời lượng phục vụ nhanh hơn.' , 'vip, fast lane', 30 UNION ALL
  SELECT 'DEV-KCAT-PAYOS', 'Thanh toán PayOS pending có nhận được vé không?' , 'Không. Vé chỉ được phát hành khi payment thành công.' , 'payos, pending, ticket', 40 UNION ALL
  SELECT 'DEV-KCAT-PAYOS', 'Thanh toán thất bại có bị trừ tiền không?' , 'Trong dataset demo, thanh toán FAILED không tạo vé và được xem là giao dịch không hoàn tất.' , 'failed, payos', 50 UNION ALL
  SELECT 'DEV-KCAT-POLICY', 'Có thể hoàn tiền sau khi check-in không?' , 'Thông thường không. Vé đã check-in được xem là đã sử dụng.' , 'refund, checked in', 60 UNION ALL
  SELECT 'DEV-KCAT-SAFETY', 'Trẻ em đi tàu lượn cần điều kiện gì?' , 'Trẻ phải đạt chiều cao tối thiểu của ride và có thể cần đi cùng người lớn tùy trò chơi.' , 'tre em, tau luon, chieu cao', 70 UNION ALL
  SELECT 'DEV-KCAT-SAFETY', 'Có được mang đồ ăn lên ride không?' , 'Không. Đồ ăn, nước uống và vật dụng lỏng lẻo cần để lại trước khi lên ride.' , 'do an, ride', 80 UNION ALL
  SELECT 'DEV-KCAT-CHECKIN', 'Mất email vé phải làm sao?' , 'Khách cung cấp order code hoặc payment code để nhân viên hỗ trợ tra cứu.' , 'email ve, order code', 90 UNION ALL
  SELECT 'DEV-KCAT-CHECKIN', 'Check-in giờ cao điểm là khi nào?' , 'Thường tập trung vào 09:00, 15:00 và 18:00 trong dữ liệu demo.' , 'cao diem, check-in', 100 UNION ALL
  SELECT 'DEV-KCAT-FOOD', 'Có khu gửi đồ không?' , 'Có mô phỏng tủ gửi đồ gần cổng và các khu đông khách.' , 'gui do, tu khoa', 110 UNION ALL
  SELECT 'DEV-KCAT-FAMILY', 'Nhóm gia đình nên mua loại vé nào?' , 'Gói gia đình giúp tối ưu chi phí nếu đi từ ba đến bốn người trở lên.' , 'gia dinh, package', 120 UNION ALL
  SELECT 'DEV-KCAT-FAMILY', 'Có khu nào phù hợp trẻ nhỏ?' , 'Các zone gia đình, đồi sương sớm và khu nước nhẹ phù hợp hơn với trẻ nhỏ.' , 'tre nho, zone', 130 UNION ALL
  SELECT 'DEV-KCAT-POLICY', 'Có thể đổi ngày sử dụng vé không?' , 'Trong dataset demo, đổi ngày được mô phỏng như một yêu cầu hỗ trợ trước ngày sử dụng.' , 'doi ngay, policy', 140 UNION ALL
  SELECT 'DEV-KCAT-TICKETS', 'Vé theo park dùng ở park khác được không?' , 'Không. Các vé demo đang gắn theo park cụ thể.' , 'park-specific, ticket', 150
) seed ON seed.category_code = kc.code
WHERE NOT EXISTS (
  SELECT 1 FROM faq existing
  WHERE existing.category_id = kc.id
    AND existing.question = seed.question
);
