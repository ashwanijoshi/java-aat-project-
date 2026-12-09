-- Seed System Default Categories for Income and Expenses
INSERT INTO categories (user_id, name, type, icon, color, is_default) VALUES
-- Default Expense Categories
(NULL, 'Food & Dining', 'EXPENSE', 'utensils', '#EF4444', TRUE),
(NULL, 'Groceries', 'EXPENSE', 'shopping-cart', '#F59E0B', TRUE),
(NULL, 'Transportation', 'EXPENSE', 'car', '#3B82F6', TRUE),
(NULL, 'Education', 'EXPENSE', 'book-open', '#8B5CF6', TRUE),
(NULL, 'Shopping', 'EXPENSE', 'shopping-bag', '#EC4899', TRUE),
(NULL, 'Entertainment', 'EXPENSE', 'film', '#10B981', TRUE),
(NULL, 'Healthcare', 'EXPENSE', 'heart-pulse', '#14B8A6', TRUE),
(NULL, 'Rent & Housing', 'EXPENSE', 'home', '#6366F1', TRUE),
(NULL, 'Utilities & Bills', 'EXPENSE', 'zap', '#F97316', TRUE),
(NULL, 'Travel', 'EXPENSE', 'plane', '#06B6D4', TRUE),
(NULL, 'Subscriptions', 'EXPENSE', 'repeat', '#A855F7', TRUE),
(NULL, 'Other Expense', 'EXPENSE', 'help-circle', '#6B7280', TRUE),

-- Default Income Categories
(NULL, 'Salary', 'INCOME', 'briefcase', '#10B981', TRUE),
(NULL, 'Freelancing', 'INCOME', 'laptop', '#06B6D4', TRUE),
(NULL, 'Business', 'INCOME', 'trending-up', '#3B82F6', TRUE),
(NULL, 'Investments', 'INCOME', 'pie-chart', '#8B5CF6', TRUE),
(NULL, 'Gifts', 'INCOME', 'gift', '#F59E0B', TRUE),
(NULL, 'Other Income', 'INCOME', 'dollar-sign', '#6B7280', TRUE);
