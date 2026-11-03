INSERT INTO language (code, name, native_name, rtl, active) VALUES
                                                                ('en', 'English', 'English',  FALSE, TRUE),
                                                                ('fr', 'French',  'Français', FALSE, TRUE),
                                                                ('ar', 'Arabic',  'العربية',  TRUE,  TRUE),
                                                                ('es', 'Spanish', 'Español',  FALSE, FALSE);

INSERT INTO currency (code, symbol, name, active) VALUES
                                                      ('TND', 'د.ت',  'Tunisian Dinar',  TRUE),
                                                      ('EUR', '€',    'Euro',            TRUE),
                                                      ('USD', '$',    'US Dollar',       TRUE),
                                                      ('GBP', '£',    'Pound Sterling',  TRUE),
                                                      ('MAD', 'د.م.', 'Moroccan Dirham', TRUE),
                                                      ('DZD', 'د.ج',  'Algerian Dinar',  TRUE),
                                                      ('CAD', 'CA$',  'Canadian Dollar', TRUE),
                                                      ('CHF', 'CHF',  'Swiss Franc',     TRUE);