CREATE TABLE knowledge_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(60) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_knowledge_categories_code UNIQUE (code)
) ENGINE=InnoDB;

CREATE TABLE knowledge_articles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    slug VARCHAR(160) NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    keywords VARCHAR(500),
    audience VARCHAR(20) NOT NULL DEFAULT 'ALL',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_knowledge_articles_slug UNIQUE (slug),
    CONSTRAINT fk_knowledge_articles_category FOREIGN KEY (category_id) REFERENCES knowledge_categories(id)
) ENGINE=InnoDB;

CREATE TABLE faq (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    question VARCHAR(500) NOT NULL,
    answer TEXT NOT NULL,
    keywords VARCHAR(500),
    audience VARCHAR(20) NOT NULL DEFAULT 'ALL',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_faq_category FOREIGN KEY (category_id) REFERENCES knowledge_categories(id)
) ENGINE=InnoDB;

CREATE TABLE chat_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_code VARCHAR(40) NOT NULL,
    user_id BIGINT NOT NULL,
    mode VARCHAR(20) NOT NULL,
    title VARCHAR(160),
    summary TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_chat_sessions_code UNIQUE (session_code),
    CONSTRAINT fk_chat_sessions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE chat_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    sender_role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    model_name VARCHAR(120),
    prompt_tokens INT,
    response_tokens INT,
    grounded BOOLEAN NOT NULL DEFAULT FALSE,
    fallback_used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_chat_messages_session FOREIGN KEY (session_id) REFERENCES chat_sessions(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_knowledge_articles_lookup ON knowledge_articles(status, audience, category_id);
CREATE INDEX idx_faq_lookup ON faq(status, audience, category_id, sort_order);
CREATE INDEX idx_chat_sessions_user_updated ON chat_sessions(user_id, updated_at);
CREATE INDEX idx_chat_messages_session_created ON chat_messages(session_id, created_at, id);

INSERT INTO knowledge_categories(code, name, description) VALUES
('VISIT', 'Tham quan', 'Giờ mở cửa, công viên, khu vực và nội quy'),
('TICKETS', 'Vé', 'Loại vé, mua vé, sử dụng vé và gợi ý vé'),
('PAYMENT', 'Thanh toán và hoàn tiền', 'Thanh toán, hủy đơn và chính sách hoàn tiền'),
('PROMOTION', 'Khuyến mãi', 'Thông tin chương trình ưu đãi'),
('OPERATIONS', 'Vận hành', 'Thông tin vận hành dành cho quản trị viên');

INSERT INTO knowledge_articles(category_id, slug, title, content, keywords, audience)
SELECT id, 'visit-rules', 'Nội quy tham quan',
       'Khách cần tuân thủ hướng dẫn an toàn tại từng khu vực, giữ vé hợp lệ trong suốt lượt tham quan và làm theo hướng dẫn của nhân viên. Trẻ em phải có người lớn giám sát. Không mang vật nguy hiểm vào công viên.',
       'nội quy,an toàn,trẻ em,vật dụng', 'ALL' FROM knowledge_categories WHERE code='VISIT';
INSERT INTO knowledge_articles(category_id, slug, title, content, keywords, audience)
SELECT id, 'ticket-purchase', 'Quy trình mua và sử dụng vé',
       'Khách chọn công viên và loại vé đang hoạt động, hoàn tất đơn hàng và thanh toán. Vé chỉ được phát hành sau khi thanh toán thành công. Khi vào cổng, khách xuất trình mã vé hợp lệ để nhân viên kiểm tra.',
       'mua vé,thanh toán,phát hành vé,check-in', 'CUSTOMER' FROM knowledge_categories WHERE code='TICKETS';
INSERT INTO knowledge_articles(category_id, slug, title, content, keywords, audience)
SELECT id, 'refund-policy', 'Chính sách hoàn tiền',
       'Yêu cầu hoàn tiền được xem xét theo trạng thái thanh toán, trạng thái sử dụng vé và điều kiện của chương trình bán vé. Chatbot chỉ giải thích chính sách; việc gửi hoặc phê duyệt hoàn tiền phải thực hiện qua chức năng nghiệp vụ được bảo vệ.',
       'hoàn tiền,hủy đơn,refund,chính sách', 'ALL' FROM knowledge_categories WHERE code='PAYMENT';
INSERT INTO knowledge_articles(category_id, slug, title, content, keywords, audience)
SELECT id, 'assistant-scope', 'Phạm vi trợ lý SmartPark',
       'Trợ lý cung cấp thông tin và phân tích chỉ-đọc từ dữ liệu đã được cấp quyền. Trợ lý không tạo, sửa, xóa dữ liệu; không thực hiện thanh toán, hoàn tiền, đặt vé hoặc thao tác quản trị.',
       'trợ lý,phạm vi,quyền hạn,read-only', 'ALL' FROM knowledge_categories WHERE code='OPERATIONS';

INSERT INTO faq(category_id, question, answer, keywords, audience, sort_order)
SELECT id, 'Tôi xem giờ mở cửa ở đâu?', 'Giờ mở và đóng cửa hiện tại được lấy từ hồ sơ công viên. Hãy hỏi tên công viên cụ thể để trợ lý cung cấp thông tin phù hợp.', 'giờ mở cửa,đóng cửa,thời gian', 'CUSTOMER', 10 FROM knowledge_categories WHERE code='VISIT';
INSERT INTO faq(category_id, question, answer, keywords, audience, sort_order)
SELECT id, 'Nên chọn loại vé nào?', 'Trợ lý có thể so sánh loại vé đang bán theo công viên, nhóm vé, giá niêm yết và tình trạng còn vé; quyết định mua cuối cùng thuộc về khách hàng.', 'gợi ý vé,loại vé,giá vé', 'CUSTOMER', 20 FROM knowledge_categories WHERE code='TICKETS';
INSERT INTO faq(category_id, question, answer, keywords, audience, sort_order)
SELECT id, 'Trợ lý có thể phê duyệt hoàn tiền không?', 'Không. Trợ lý chỉ giải thích chính sách và không được thực hiện hay phê duyệt giao dịch.', 'hoàn tiền,phê duyệt,refund', 'ALL', 30 FROM knowledge_categories WHERE code='PAYMENT';
