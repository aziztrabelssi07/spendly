-- Sprint 3: categories (E-04), default currency backfill (E-06)
CREATE TABLE category (
    id   BIGSERIAL PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE category_translation (
    id          BIGSERIAL PRIMARY KEY,
    category_id BIGINT       NOT NULL REFERENCES category (id) ON DELETE CASCADE,
    language_id BIGINT       NOT NULL REFERENCES language (id),
    name        VARCHAR(100) NOT NULL,
    CONSTRAINT uq_category_translation UNIQUE (category_id, language_id)
);

INSERT INTO category (code) VALUES
    ('GROCERIES'), ('RESTAURANT'), ('TRANSPORT'), ('HEALTH'), ('SHOPPING'),
    ('HOME'), ('BILLS'), ('ENTERTAINMENT'), ('EDUCATION'), ('OTHER');

INSERT INTO category_translation (category_id, language_id, name)
SELECT c.id, l.id, v.name
FROM (VALUES
    ('GROCERIES',     'en', 'Groceries'),
    ('GROCERIES',     'fr', 'Courses'),
    ('GROCERIES',     'ar', 'المواد الغذائية'),
    ('RESTAURANT',    'en', 'Restaurants & cafés'),
    ('RESTAURANT',    'fr', 'Restaurants et cafés'),
    ('RESTAURANT',    'ar', 'المطاعم والمقاهي'),
    ('TRANSPORT',     'en', 'Transport'),
    ('TRANSPORT',     'fr', 'Transport'),
    ('TRANSPORT',     'ar', 'النقل'),
    ('HEALTH',        'en', 'Health'),
    ('HEALTH',        'fr', 'Santé'),
    ('HEALTH',        'ar', 'الصحة'),
    ('SHOPPING',      'en', 'Shopping'),
    ('SHOPPING',      'fr', 'Shopping'),
    ('SHOPPING',      'ar', 'التسوق'),
    ('HOME',          'en', 'Home'),
    ('HOME',          'fr', 'Maison'),
    ('HOME',          'ar', 'المنزل'),
    ('BILLS',         'en', 'Bills & services'),
    ('BILLS',         'fr', 'Factures et services'),
    ('BILLS',         'ar', 'الفواتير والخدمات'),
    ('ENTERTAINMENT', 'en', 'Entertainment'),
    ('ENTERTAINMENT', 'fr', 'Loisirs'),
    ('ENTERTAINMENT', 'ar', 'الترفيه'),
    ('EDUCATION',     'en', 'Education'),
    ('EDUCATION',     'fr', 'Éducation'),
    ('EDUCATION',     'ar', 'التعليم'),
    ('OTHER',         'en', 'Other'),
    ('OTHER',         'fr', 'Autre'),
    ('OTHER',         'ar', 'أخرى')
) AS v (code, lang, name)
JOIN category c ON c.code = v.code
JOIN language l ON l.code = v.lang;

ALTER TABLE expense ADD COLUMN category_id BIGINT REFERENCES category (id);

-- Expenses created before this migration: give them a category and the user's currency
UPDATE expense
SET category_id = (SELECT id FROM category WHERE code = 'OTHER')
WHERE category_id IS NULL;

UPDATE expense e
SET currency_id = u.currency_id
FROM users u
WHERE e.user_id = u.id AND e.currency_id IS NULL;
