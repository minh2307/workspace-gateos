
create table retail_items (
        price decimal(15,2) not null,
        stock_quantity integer not null,
        created_at datetime(6),
        id bigint not null auto_increment,
        retail_shop_id bigint not null,
        sku varchar(50) not null,
        name varchar(200) not null,
        status enum ('ACTIVE','DISCONTINUED','OUT_OF_STOCK') not null,
        primary key (id)
    ) engine=InnoDB;

create table retail_shops (
        created_at datetime(6),
        id bigint not null auto_increment,
        park_id bigint not null,
        code varchar(20) not null,
        name varchar(150) not null,
        status enum ('ACTIVE','CLOSED') not null,
        primary key (id)
    ) engine=InnoDB;

alter table retail_items 
       add constraint UKgvo3luvp6772bxvou3sifj1ke unique (sku);

alter table retail_shops 
       add constraint UK6lw5krnte0tgrgnhj4x0pl4q3 unique (code);
