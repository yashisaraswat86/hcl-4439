
-- ============================================
-- TCL TASKS
-- ============================================

USE school_db;


-- ============================================
-- TASK 1: COMMIT AND ROLLBACK
-- ============================================

-- 1. Disable autocommit

SET autocommit = 0;


-- 2. Start a transaction and update one student's score to 100

START TRANSACTION;

UPDATE marks
SET score = 100
WHERE mark_id = 1;

-- Verify updated score
SELECT * FROM marks
WHERE mark_id = 1;


-- 3. Rollback and check the score again

ROLLBACK;

SELECT * FROM marks
WHERE mark_id = 1;

-- The original score will be restored.


-- 4. Repeat the same steps, but use COMMIT

START TRANSACTION;

UPDATE marks
SET score = 100
WHERE mark_id = 1;

-- Verify updated score
SELECT * FROM marks
WHERE mark_id = 1;

COMMIT;

-- Check the score again
SELECT * FROM marks
WHERE mark_id = 1;

-- The updated score (100) is permanently saved.


-- ============================================
-- TASK 2: SAVEPOINTS
-- ============================================

-- 1. Start a transaction

START TRANSACTION;


-- 2. Insert a new student, then create SAVEPOINT s1

INSERT INTO students
(name, email, age, hometown, admission_date, phone)
VALUES
('Rohit Kumar', 'rohit@gmail.com', 21, 'Delhi', '2026-11-26', '9876500001');

SAVEPOINT s1;


-- 3. Insert a second student, then create SAVEPOINT s2

INSERT INTO students
(name, email, age, hometown, admission_date, phone)
VALUES
('Neha Sharma', 'neha@gmail.com', 20, 'Noida', '2026-11-26', '9876500002');

SAVEPOINT s2;


-- 4. Delete one mark record

DELETE FROM marks
WHERE mark_id = 2;

-- Verify deletion
SELECT * FROM marks
WHERE mark_id = 2;


-- 5. Rollback to s2 and check which changes remain

ROLLBACK TO SAVEPOINT s2;

-- Check students
SELECT * FROM students
WHERE email IN ('rohit@gmail.com', 'neha@gmail.com');

-- Check marks
SELECT * FROM marks
WHERE mark_id = 2;

-- Both students exist and the deleted mark is restored.


-- 6. Rollback to s1 and check again, then COMMIT

ROLLBACK TO SAVEPOINT s1;

-- Check students again
SELECT * FROM students
WHERE email IN ('rohit@gmail.com', 'neha@gmail.com');

-- Only Rohit will exist.
-- Neha's insertion has been rolled back.

-- Commit remaining changes
COMMIT;


-- ============================================
-- 7. WHY TRUNCATE OR DROP CANNOT BE ROLLED BACK
-- ============================================

-- TRUNCATE TABLE marks;
-- DROP TABLE students;

-- These are DDL commands in MySQL.
-- They cause an implicit COMMIT.
-- Therefore, their effects cannot be undone
-- using ROLLBACK.


-- ============================================
-- RESET AUTOCOMMIT
-- ============================================

SET autocommit = 1;


-- ============================================
-- VERIFY FINAL RESULTS
-- ============================================

SELECT * FROM students;

SELECT * FROM marks;

-- ============================================
-- END OF TCL TASKS
-- ============================================
