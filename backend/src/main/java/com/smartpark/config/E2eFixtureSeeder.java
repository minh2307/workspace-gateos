package com.smartpark.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
@Profile("e2e")
@RequiredArgsConstructor
public class E2eFixtureSeeder implements CommandLineRunner {
    public static final String TEST_ONLY_PASSWORD = "E2e-Only-Password-2026!";
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (count("users") > 0) return;
        role("ADMIN", "Administrator"); role("CUSTOMER", "Customer");
        role("STAFF", "Staff"); role("EMPLOYEE", "Employee");
        user("e2e-admin", "e2e-admin@invalid.test", "ADMIN");
        user("e2e-customer-a", "e2e-a@invalid.test", "CUSTOMER");
        user("e2e-customer-b", "e2e-b@invalid.test", "CUSTOMER");
        user("e2e-employee-a", "e2e-employee-a@invalid.test", "STAFF");
        user("e2e-employee-b", "e2e-employee-b@invalid.test", "STAFF");

        long userA = id("users", "username", "e2e-customer-a");
        long userB = id("users", "username", "e2e-customer-b");
        long staffA = id("users", "username", "e2e-employee-a");
        long staffB = id("users", "username", "e2e-employee-b");
        jdbc.update("INSERT INTO customers(user_id,full_name,phone,status,created_at) VALUES(?,?,?,?,NOW(6))", userA,"E2E Customer A","0900010001","ACTIVE");
        jdbc.update("INSERT INTO customers(user_id,full_name,phone,status,created_at) VALUES(?,?,?,?,NOW(6))", userB,"E2E Customer B","0900010002","ACTIVE");
        long customerA = id("customers", "user_id", userA); long customerB = id("customers", "user_id", userB);
        jdbc.update("INSERT INTO employees(user_id,full_name,email,status,created_at) VALUES(?,?,?,?,NOW(6))",staffA,"E2E Employee A","staff-a@invalid.test","ACTIVE");
        jdbc.update("INSERT INTO employees(user_id,full_name,email,status,created_at) VALUES(?,?,?,?,NOW(6))",staffB,"E2E Employee B","staff-b@invalid.test","ACTIVE");
        long employeeA=id("employees","user_id",staffA), employeeB=id("employees","user_id",staffB);

        park("E2E-PARK-A","E2E Park A"); park("E2E-PARK-B","E2E Park B");
        long parkA=id("parks","code","E2E-PARK-A"), parkB=id("parks","code","E2E-PARK-B");
        jdbc.update("INSERT INTO zones(park_id,code,name,max_capacity,status,created_at) VALUES(?,?,?,?,?,NOW(6))",parkA,"E2E-ZONE-A","Zone A",100,"ACTIVE");
        jdbc.update("INSERT INTO zones(park_id,code,name,max_capacity,status,created_at) VALUES(?,?,?,?,?,NOW(6))",parkB,"E2E-ZONE-B","Zone B",100,"ACTIVE");
        long zoneA=id("zones","code","E2E-ZONE-A"), zoneB=id("zones","code","E2E-ZONE-B");
        jdbc.update("INSERT INTO employee_park_assignments(employee_id,park_id,assignment_role,status,assigned_from,created_at,updated_at) VALUES(?,?,?,?,NOW(6),NOW(6),NOW(6))",employeeA,parkA,"GATE_STAFF","ACTIVE");
        jdbc.update("INSERT INTO employee_park_assignments(employee_id,park_id,assignment_role,status,assigned_from,created_at,updated_at) VALUES(?,?,?,?,NOW(6),NOW(6),NOW(6))",employeeB,parkB,"GATE_STAFF","ACTIVE");

        jdbc.update("INSERT INTO rides(zone_id,code,name,capacity,status,created_at) VALUES(?,?,?,?,?,NOW(6))",zoneA,"E2E-RIDE-A","Ride A",20,"ACTIVE");
        jdbc.update("INSERT INTO rides(zone_id,code,name,capacity,status,created_at) VALUES(?,?,?,?,?,NOW(6))",zoneB,"E2E-RIDE-B","Ride B",20,"ACTIVE");
        long rideA=id("rides","code","E2E-RIDE-A"), rideB=id("rides","code","E2E-RIDE-B");
        jdbc.update("INSERT INTO ride_maintenances(ride_id,start_time,end_time,reason,status,created_at) VALUES(?,?,?,?,?,NOW(6))",rideA,Timestamp.valueOf(LocalDateTime.now().plusDays(1)),Timestamp.valueOf(LocalDateTime.now().plusDays(1).plusHours(1)),"E2E A","SCHEDULED");
        jdbc.update("INSERT INTO ride_maintenances(ride_id,start_time,end_time,reason,status,created_at) VALUES(?,?,?,?,?,NOW(6))",rideB,Timestamp.valueOf(LocalDateTime.now().plusDays(1)),Timestamp.valueOf(LocalDateTime.now().plusDays(1).plusHours(1)),"E2E B","SCHEDULED");
        jdbc.update("INSERT INTO incidents(zone_id,reporter_id,description,severity,status,created_at) VALUES(?,?,?,?,?,NOW(6))",zoneA,employeeA,"E2E Incident A","LOW","OPEN");
        jdbc.update("INSERT INTO incidents(zone_id,reporter_id,description,severity,status,created_at) VALUES(?,?,?,?,?,NOW(6))",zoneB,employeeB,"E2E Incident B","LOW","OPEN");

        jdbc.update("INSERT INTO ticket_types(park_id,name,standard_price,total_quantity,available_quantity,type,status,created_at) VALUES(?,?,?,?,?,?,?,NOW(6))",parkA,"E2E Adult A",100000,100,100,"ADULT","ACTIVE");
        jdbc.update("INSERT INTO ticket_types(park_id,name,standard_price,total_quantity,available_quantity,type,status,created_at) VALUES(?,?,?,?,?,?,?,NOW(6))",parkB,"E2E Adult B",100000,100,100,"ADULT","ACTIVE");
        jdbc.update("INSERT INTO ticket_types(park_id,name,standard_price,total_quantity,available_quantity,type,status,created_at) VALUES(?,?,?,?,?,?,?,NOW(6))",parkA,"E2E Inventory Limited",125000,2,2,"DAILY","ACTIVE");
        long typeA=id("ticket_types","name","E2E Adult A"), typeB=id("ticket_types","name","E2E Adult B");
        booking(customerA,"E2E-BOOKING-A"); booking(customerB,"E2E-BOOKING-B");
        long bookingA=id("bookings","booking_code","E2E-BOOKING-A"), bookingB=id("bookings","booking_code","E2E-BOOKING-B");
        order(customerA,bookingA,"E2E-ORDER-A"); order(customerB,bookingB,"E2E-ORDER-B");
        jdbc.update("INSERT INTO tickets(booking_id,customer_id,ticket_type_id,ticket_code,status,valid_date,created_at) VALUES(?,?,?,?,?,?,NOW(6))",bookingA,customerA,typeA,"E2E-TICKET-A","PAID",Date.valueOf(LocalDate.now()));
        jdbc.update("INSERT INTO tickets(booking_id,customer_id,ticket_type_id,ticket_code,status,valid_date,created_at) VALUES(?,?,?,?,?,?,NOW(6))",bookingB,customerB,typeB,"E2E-TICKET-B","PAID",Date.valueOf(LocalDate.now()));

        if (jdbc.queryForObject("SELECT COUNT(*) FROM payment_methods WHERE code='PAYOS'", Integer.class) == 0) {
            jdbc.update("INSERT INTO payment_methods(code,name,provider,status) VALUES('PAYOS','PayOS','PAYOS','ACTIVE')");
        }
        long method=id("payment_methods","code","PAYOS");
        payment(id("orders","order_code","E2E-ORDER-A"),method,"E2E-PAY-A");
        payment(id("orders","order_code","E2E-ORDER-B"),method,"E2E-PAY-B");
        jdbc.update("INSERT INTO membership_tiers(code,name,discount_percentage,points_multiplier,min_spend) VALUES('E2E','E2E Tier',0,1,0)");
        long tier=id("membership_tiers","code","E2E");
        membership(customerA,tier,"E2E-MEMBER-A"); membership(customerB,tier,"E2E-MEMBER-B");
        jdbc.update("INSERT INTO carts(user_id,created_at,updated_at) VALUES(?,NOW(6),NOW(6))",userA);
        jdbc.update("INSERT INTO carts(user_id,created_at,updated_at) VALUES(?,NOW(6),NOW(6))",userB);
        jdbc.update("INSERT INTO cart_items(cart_id,ticket_type_id,quantity) VALUES(?,?,1)",id("carts","user_id",userA),typeA);
        jdbc.update("INSERT INTO cart_items(cart_id,ticket_type_id,quantity) VALUES(?,?,1)",id("carts","user_id",userB),typeB);
        jdbc.update("INSERT INTO feedbacks(customer_id,category,content,rating,status,created_at) VALUES(?,?,?,?,?,NOW(6))",customerA,"OTHER","E2E Feedback A",5,"OPEN");
        jdbc.update("INSERT INTO feedbacks(customer_id,category,content,rating,status,created_at) VALUES(?,?,?,?,?,NOW(6))",customerB,"OTHER","E2E Feedback B",4,"OPEN");
        System.out.println(">>> E2E FIXTURES READY (test-only profile, password not logged) <<<");
    }

    private void role(String code,String name){ jdbc.update("INSERT INTO roles(code,name,created_at) VALUES(?,?,NOW(6))",code,name); }
    private void user(String username,String email,String role){ jdbc.update("INSERT INTO users(username,email,password_hash,status,failed_login_attempts,created_at,updated_at) VALUES(?,?,?,?,0,NOW(6),NOW(6))",username,email,passwordEncoder.encode(TEST_ONLY_PASSWORD),"ACTIVE"); jdbc.update("INSERT INTO user_roles(user_id,role_id) VALUES(?,?)",id("users","username",username),id("roles","code",role)); }
    private void park(String code,String name){ jdbc.update("INSERT INTO parks(code,name,address,max_capacity,open_time,close_time,status,created_at) VALUES(?,?,?,?,?,?,?,NOW(6))",code,name,"E2E",1000,"08:00:00","22:00:00","ACTIVE"); }
    private void booking(long customer,String code){ jdbc.update("INSERT INTO bookings(customer_id,booking_code,total_amount,discount_amount,payment_status,status,expires_at,created_at,updated_at) VALUES(?,?,100000,0,'PAID','PAID',?,NOW(6),NOW(6))",customer,code,Timestamp.valueOf(LocalDateTime.now().plusDays(1))); }
    private void order(long customer,long booking,String code){ jdbc.update("INSERT INTO orders(customer_id,booking_id,order_code,subtotal,discount_amount,tax_amount,total_amount,status,created_at,updated_at) VALUES(?,?,?,100000,0,0,100000,'PENDING',NOW(6),NOW(6))",customer,booking,code); }
    private void payment(long order,long method,String ref){ jdbc.update("INSERT INTO payments(order_id,payment_method_id,provider,payment_code,transaction_reference,checkout_url,amount,status,payment_time) VALUES(?,?,'PAYOS',?,?,?,?,'SUCCESS',NOW(6))",order,method,"PAY-"+ref,ref,"https://pay.payos.vn/web/e2e",100000); }
    private void membership(long customer,long tier,String code){ jdbc.update("INSERT INTO memberships(customer_id,tier_id,membership_code,points,join_date,status,created_at) VALUES(?,?,?,100,?,'ACTIVE',NOW(6))",customer,tier,code,Date.valueOf(LocalDate.now())); }
    private long id(String table,String column,Object value){ return jdbc.queryForObject("SELECT id FROM "+table+" WHERE "+column+"=?",Long.class,value); }
    private int count(String table){ return jdbc.queryForObject("SELECT COUNT(*) FROM "+table,Integer.class); }
}
