create sequence if not exists booking_seq;
create table if not exists bookings(id bigint primary key,user_id bigint not null,seat_id bigint not null,slot bigint not null,state varchar not null,checked_at bigint,deadline bigint not null);
create index if not exists idx_bookings_slot on bookings(slot);
create index if not exists idx_bookings_due on bookings(state,deadline);
create table if not exists claims(booking_id bigint primary key,seat_id bigint not null,user_id bigint not null,slot bigint not null,unique(seat_id,slot),unique(user_id,slot));
create table if not exists delivery(event_key varchar primary key,user_id bigint not null,kind varchar not null,message varchar not null);
