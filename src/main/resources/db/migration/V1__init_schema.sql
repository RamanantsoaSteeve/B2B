CREATE TABLE app_user (
    id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE managers (
    id UUID PRIMARY KEY REFERENCES app_user(id) ON DELETE CASCADE,
    personal_phone VARCHAR(25) NOT NULL,
    service_name VARCHAR(120) NOT NULL,
    location VARCHAR(120) NOT NULL,
    country VARCHAR(80) NOT NULL,
    manager_status VARCHAR(30) NOT NULL
);

CREATE TABLE clients (
    id UUID PRIMARY KEY REFERENCES app_user(id) ON DELETE CASCADE
);

CREATE TABLE products (
    id UUID PRIMARY KEY,
    manager_id UUID NOT NULL REFERENCES managers(id),
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    price NUMERIC(12, 2) NOT NULL,
    stock_quantity INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE commandes (
    id UUID PRIMARY KEY,
    client_id UUID NOT NULL REFERENCES clients(id),
    status VARCHAR(30) NOT NULL,
    total_amount NUMERIC(12, 2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE commande_items (
    id UUID PRIMARY KEY,
    commande_id UUID NOT NULL REFERENCES commandes(id) ON DELETE CASCADE,
    product_id UUID NOT NULL REFERENCES products(id),
    quantity INTEGER NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL
);