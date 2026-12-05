-- Ausgangsschema des Sport Clubs (aus den JPA-Entities abgeleitet).
-- Hibernate prueft beim Start nur dagegen (ddl-auto=validate); Aenderungen kommen als neue
-- Migration V2__..., V3__... dazu, bestehende Dateien werden nie mehr geaendert.
-- Spaltennamen mit Leerzeichen stammen aus den @Column-Namen und muessen in Anfuehrungszeichen stehen.

-- IDs vergibt Hibernate ueber Sequenzen in 50er-Bloecken (Standard von @GeneratedValue)
create sequence app_user_seq start with 1 increment by 50;
create sequence coach_seq start with 1 increment by 50;
create sequence player_seq start with 1 increment by 50;
create sequence skill_seq start with 1 increment by 50;
create sequence stadium_seq start with 1 increment by 50;
create sequence team_seq start with 1 increment by 50;

create table app_user (
    "user id"       integer      not null primary key,
    username        varchar(255) not null unique,
    "password hash" varchar(255) not null,
    role            varchar(255) not null check (role in ('ADMIN', 'USER'))
);

create table stadium (
    stadiumid    integer not null primary key,
    stadium_name varchar(255),
    ort          varchar(255)
);

create table team (
    "team id" integer not null primary key,
    name      varchar(255),
    worth     numeric(19, 2),
    stadion   integer unique constraint fk_team_stadium references stadium
);

create table coach (
    "coach id" integer not null primary key,
    name       varchar(255)
);

create table coaches_teams (
    "coach id" integer not null constraint fk_coaches_teams_coach references coach,
    "team id"  integer not null constraint fk_coaches_teams_team references team
);

create table player (
    "player id"    integer not null primary key,
    name           varchar(255),
    "image url"    varchar(1000),
    "image source" varchar(500),
    team           integer constraint fk_player_team references team,
    coach          integer constraint fk_player_coach references coach
);

-- Skill-Typ als Ordinal des Enums SkillType (Technic=0, Physic, Mental, Defence, Attack, Keeper=5)
create table skill (
    "skill id"   integer not null primary key,
    "skill type" smallint check ("skill type" between 0 and 5)
);

create table player_skill (
    playerid      integer not null constraint fk_player_skill_player references player,
    skillid       integer not null constraint fk_player_skill_skill references skill,
    "skill level" integer,
    primary key (playerid, skillid)
);

-- Ueberbleibsel ohne Bezug zum Rest des Modells (Paket Pet/)
create table pets (
    id   integer not null primary key,
    name varchar(255),
    age  float(53)
);

-- Fremdschluessel ohne automatischen Index: fuer die haeufigen Joins anlegen
create index ix_player_team on player (team);
create index ix_player_coach on player (coach);
create index ix_coaches_teams_team on coaches_teams ("team id");
create index ix_coaches_teams_coach on coaches_teams ("coach id");
create index ix_player_skill_skill on player_skill (skillid);
