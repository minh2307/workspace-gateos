import json

collection = {
    "info": {
        "name": "SmartPark Enterprise API",
        "description": "Toàn bộ API cho 15 domain của hệ thống Smart Park (Auth, Customer, Park, Ticket, Order...)",
        "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
    },
    "variable": [
        {"key": "base_url", "value": "http://localhost:8080", "type": "string"},
        {"key": "token", "value": "", "type": "string"}
    ],
    "item": []
}

def create_request(name, method, url_path, body=None, requires_auth=True, test_script=None):
    req = {
        "name": name,
        "request": {
            "method": method,
            "header": [{"key": "Content-Type", "value": "application/json"}],
            "url": {
                "raw": f"{{{{base_url}}}}/{url_path}",
                "host": ["{{base_url}}"],
                "path": url_path.split("/")
            }
        },
        "response": []
    }
    
    if body:
        req["request"]["body"] = {
            "mode": "raw",
            "raw": json.dumps(body, indent=4)
        }
        
    if requires_auth:
        req["request"]["auth"] = {
            "type": "bearer",
            "bearer": [{"key": "token", "value": "{{token}}", "type": "string"}]
        }
        
    if test_script:
        req["event"] = [
            {
                "listen": "test",
                "script": {
                    "exec": test_script,
                    "type": "text/javascript"
                }
            }
        ]
        
    return req

# 1. Auth Module
login_script = [
    "var jsonData = pm.response.json();",
    "if (jsonData.data && jsonData.data.accessToken) {",
    "    pm.collectionVariables.set('token', jsonData.data.accessToken);",
    "    console.log('Access Token đã được lưu tự động!');",
    "}"
]

collection["item"].append({
    "name": "1. Auth",
    "item": [
        create_request("Register", "POST", "api/v1/auth/register", {"username": "admin123", "password": "password", "email": "admin@smartpark.com"}, False),
        create_request("Login", "POST", "api/v1/auth/login", {"username": "admin123", "password": "password"}, False, login_script),
        create_request("Get My Profile", "GET", "api/v1/auth/me")
    ]
})

# 2. Customer Module
collection["item"].append({
    "name": "2. Customers",
    "item": [
        create_request("Get All Customers", "GET", "api/v1/customers"),
        create_request("Create Customer", "POST", "api/v1/customers", {"fullName": "Nguyễn Khách", "phone": "0988777666", "email": "khach@email.com", "address": "HN", "gender": "MALE"}),
        create_request("Get Customer by ID", "GET", "api/v1/customers/1"),
        create_request("Update Customer", "PUT", "api/v1/customers/1", {"fullName": "Nguyễn Khách VIP", "phone": "0988777666"}),
        create_request("Soft Delete Customer", "DELETE", "api/v1/customers/1")
    ]
})

# 3. Employee
collection["item"].append({
    "name": "3. Employees",
    "item": [
        create_request("Get All Employees", "GET", "api/v1/employees"),
        create_request("Create Employee", "POST", "api/v1/employees", {"fullName": "Trần Nhân Viên", "phone": "0900111222", "email": "nv@smartpark.com", "salary": 20000000}),
        create_request("Delete Employee", "DELETE", "api/v1/employees/1")
    ]
})

# 4. Park
collection["item"].append({
    "name": "4. Parks & Zones",
    "item": [
        create_request("Get All Parks", "GET", "api/v1/parks"),
        create_request("Create Park", "POST", "api/v1/parks", {"name": "Wonderland", "code": "P_WON", "maxCapacity": 10000}),
        create_request("Get Park Zones", "GET", "api/v1/parks/1/zones"),
        create_request("Create Zone", "POST", "api/v1/parks/1/zones", {"name": "Water Park", "code": "Z_WATER", "maxCapacity": 2000})
    ]
})

# 5. Ride
collection["item"].append({
    "name": "5. Rides",
    "item": [
        create_request("Get All Rides", "GET", "api/v1/rides"),
        create_request("Create Ride in Zone", "POST", "api/v1/rides/zones/1", {"name": "Roller Coaster", "code": "R_COASTER", "capacityPerRun": 24, "durationMinutes": 5}),
        create_request("Update Ride Status", "PATCH", "api/v1/rides/1/status?status=MAINTENANCE"),
        create_request("Create Ride Schedule", "POST", "api/v1/rides/1/schedules", {"startTime": "08:00:00", "endTime": "12:00:00"})
    ]
})

# 6. Ticket
collection["item"].append({
    "name": "6. Tickets",
    "item": [
        create_request("Get All Tickets", "GET", "api/v1/tickets"),
        create_request("Issue Ticket", "POST", "api/v1/tickets/issue?customerId=1&ticketTypeId=1"),
        create_request("Get By Code", "GET", "api/v1/tickets/code/TICKET_CODE_HERE"),
        create_request("Check-In Ticket", "POST", "api/v1/tickets/check-in/TICKET_CODE_HERE")
    ]
})

# 7. Booking
collection["item"].append({
    "name": "7. Bookings",
    "item": [
        create_request("Get All Bookings", "GET", "api/v1/bookings"),
        create_request("Update Status", "PATCH", "api/v1/bookings/1/status?status=CONFIRMED")
    ]
})

# 8. Order
collection["item"].append({
    "name": "8. Orders",
    "item": [
        create_request("Get All Orders", "GET", "api/v1/orders"),
        create_request("Update Status", "PATCH", "api/v1/orders/1/status?status=PAID")
    ]
})

# 9. Membership
collection["item"].append({
    "name": "9. Memberships",
    "item": [
        create_request("Get All Memberships", "GET", "api/v1/memberships"),
        create_request("Update Tier", "PATCH", "api/v1/memberships/1/tier?tierId=2")
    ]
})

# 10. Promotion
collection["item"].append({
    "name": "10. Promotions & Coupons",
    "item": [
        create_request("Get All Promotions", "GET", "api/v1/promotions"),
        create_request("Create Promotion", "POST", "api/v1/promotions", {"name": "Summer Sale", "description": "Discount 20%"}),
        create_request("Get All Coupons", "GET", "api/v1/promotions/coupons"),
        create_request("Create Coupon", "POST", "api/v1/promotions/1/coupons", {"code": "SUMMER20", "discountValue": 20000})
    ]
})

# 11. Food
collection["item"].append({
    "name": "11. Food",
    "item": [
        create_request("Get All Food Items", "GET", "api/v1/foods"),
        create_request("Create Food Item", "POST", "api/v1/foods", {"name": "Burger", "price": 50000}),
        create_request("Delete Food Item", "DELETE", "api/v1/foods/1")
    ]
})

# 12. Retail
collection["item"].append({
    "name": "12. Retail",
    "item": [
        create_request("Get All Retail Items", "GET", "api/v1/retails"),
        create_request("Create Retail Item", "POST", "api/v1/retails", {"name": "Teddy Bear", "sku": "TEDDY01", "price": 100000, "stockQuantity": 50}),
        create_request("Update Stock", "PATCH", "api/v1/retails/1/stock?quantity=45")
    ]
})

# 13. Parking
collection["item"].append({
    "name": "13. Parking",
    "item": [
        create_request("Get Parking Txs", "GET", "api/v1/parking/transactions"),
        create_request("Create Parking Tx", "POST", "api/v1/parking/transactions", {"licensePlate": "29A-12345", "vehicleType": "CAR"})
    ]
})

# 14. Locker
collection["item"].append({
    "name": "14. Lockers",
    "item": [
        create_request("Get Lockers", "GET", "api/v1/lockers"),
        create_request("Create Locker", "POST", "api/v1/lockers", {"lockerCode": "L01", "zoneId": 1}),
        create_request("Get Locker Txs", "GET", "api/v1/lockers/transactions")
    ]
})

# 15. Feedback & Incident & Audit
collection["item"].append({
    "name": "15. Operations (Feedback, Incident, Audit)",
    "item": [
        create_request("Get Feedbacks", "GET", "api/v1/feedbacks"),
        create_request("Create Feedback", "POST", "api/v1/feedbacks", {"rating": 5, "comment": "Great park!"}),
        create_request("Get Incidents", "GET", "api/v1/incidents"),
        create_request("Report Incident", "POST", "api/v1/incidents", {"reporterId": 1, "description": "Lost child", "severity": "HIGH"}),
        create_request("Get Audit Logs", "GET", "api/v1/audit-logs")
    ]
})

with open("SmartPark_API_Collection.json", "w", encoding="utf-8") as f:
    json.dump(collection, f, ensure_ascii=False, indent=2)

print("Collection generated successfully!")
