create table carts (
        created_at datetime(6),
        id bigint not null auto_increment,
        updated_at datetime(6),
        user_id bigint not null,
        primary key (id)
    ) engine=InnoDB;

create table cart_items (
        quantity integer not null,
        cart_id bigint not null,
        id bigint not null auto_increment,
        ticket_type_id bigint not null,
        primary key (id)
    ) engine=InnoDB;

alter table carts
       add constraint UK_carts_user unique (user_id);

alter table cart_items
       add constraint uk_cart_ticket_type unique (cart_id, ticket_type_id);

alter table carts
       add constraint FK_carts_user
       foreign key (user_id)
       references users (id);

alter table cart_items
       add constraint FK_cart_items_cart
       foreign key (cart_id)
       references carts (id);

alter table cart_items
       add constraint FK_cart_items_ticket_type
       foreign key (ticket_type_id)
       references ticket_types (id);
