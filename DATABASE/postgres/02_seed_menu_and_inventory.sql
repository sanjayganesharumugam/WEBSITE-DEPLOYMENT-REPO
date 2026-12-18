-- Menu and sample inventory (PostgreSQL). Run once after 01_schema.sql.
INSERT INTO DISH (NAME, DESCRIPTION, CATEGORY, PRICE, IMAGE_URL, AVAILABLE)
VALUES ('Truffle Mushroom Risotto', 'Creamy arborio rice with wild mushrooms and truffle oil.', 'Mains', 549, 'images/food/risotto.jpg', TRUE);
INSERT INTO DISH (NAME, DESCRIPTION, CATEGORY, PRICE, IMAGE_URL, AVAILABLE)
VALUES ('Paneer Tikka', 'Tandoor-charred paneer with peppers and mint chutney.', 'Starters', 329, 'images/food/paneer-tikka.jpg', TRUE);
INSERT INTO DISH (NAME, DESCRIPTION, CATEGORY, PRICE, IMAGE_URL, AVAILABLE)
VALUES ('Classic Margherita', 'Tomato, fresh mozzarella, basil and extra-virgin olive oil.', 'Mains', 429, 'images/food/margherita.jpg', TRUE);
INSERT INTO DISH (NAME, DESCRIPTION, CATEGORY, PRICE, IMAGE_URL, AVAILABLE)
VALUES ('Garden Caesar Salad', 'Crisp greens, parmesan, house croutons and Caesar dressing.', 'Starters', 289, 'images/food/caesar-salad.jpg', TRUE);
INSERT INTO DISH (NAME, DESCRIPTION, CATEGORY, PRICE, IMAGE_URL, AVAILABLE)
VALUES ('Chocolate Fondant', 'Warm dark chocolate cake with a molten center.', 'Desserts', 249, 'images/food/fondant.jpg', TRUE);
INSERT INTO DISH (NAME, DESCRIPTION, CATEGORY, PRICE, IMAGE_URL, AVAILABLE)
VALUES ('Rose and Lychee Cooler', 'A refreshing sparkling rose, lime and lychee drink.', 'Drinks', 179, 'images/food/rose-cooler.jpg', TRUE);


INSERT INTO INVENTORY_ITEM (NAME, UNIT, QUANTITY, LOW_STOCK_THRESHOLD)
VALUES ('Arborio rice', 'kg', 18, 5);
INSERT INTO INVENTORY_ITEM (NAME, UNIT, QUANTITY, LOW_STOCK_THRESHOLD)
VALUES ('Mozzarella', 'kg', 8, 3);
INSERT INTO INVENTORY_ITEM (NAME, UNIT, QUANTITY, LOW_STOCK_THRESHOLD)
VALUES ('Paneer', 'kg', 6, 2);
INSERT INTO INVENTORY_ITEM (NAME, UNIT, QUANTITY, LOW_STOCK_THRESHOLD)
VALUES ('Dark chocolate', 'kg', 4, 1);
INSERT INTO INVENTORY_ITEM (NAME, UNIT, QUANTITY, LOW_STOCK_THRESHOLD)
VALUES ('Fresh basil', 'bunch', 12, 4);

