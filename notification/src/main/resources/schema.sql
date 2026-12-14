create table if not exists notices(event_key varchar primary key,user_id bigint not null,kind varchar not null,message varchar not null,created_at timestamp default current_timestamp);
