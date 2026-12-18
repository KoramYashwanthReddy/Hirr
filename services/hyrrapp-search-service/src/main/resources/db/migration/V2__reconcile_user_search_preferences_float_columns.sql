-- Reconcile user_search_preferences weight and experience columns from NUMERIC to DOUBLE PRECISION
-- to match JPA Double mappings under Hibernate ddl-auto=validate in production.

ALTER TABLE user_search_preferences ALTER COLUMN location_boost_weight SET DATA TYPE DOUBLE PRECISION;
ALTER TABLE user_search_preferences ALTER COLUMN employment_boost_weight SET DATA TYPE DOUBLE PRECISION;
ALTER TABLE user_search_preferences ALTER COLUMN min_experience_years SET DATA TYPE DOUBLE PRECISION;
ALTER TABLE user_search_preferences ALTER COLUMN max_experience_years SET DATA TYPE DOUBLE PRECISION;
ALTER TABLE user_search_preferences ALTER COLUMN experience_boost_weight SET DATA TYPE DOUBLE PRECISION;
ALTER TABLE user_search_preferences ALTER COLUMN skill_boost_weight SET DATA TYPE DOUBLE PRECISION;
ALTER TABLE user_search_preferences ALTER COLUMN industry_boost_weight SET DATA TYPE DOUBLE PRECISION;
