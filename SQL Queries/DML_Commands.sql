
-- ============================================
-- DML TASKS
-- DML stands for Data Manipulation Language.
-- It is used to insert, retrieve, update, and delete table records.
-- ============================================


-- Select school_db as the current database.
-- All subsequent operations will be performed inside this database.
USE school_db;


-- ============================================
-- TASK 1: INSERT DATA
-- ============================================

-- 1. Insert one student using a single INSERT statement.

-- INSERT INTO specifies the table in which data will be inserted.
-- The column names specify where each value should be stored.
-- VALUES provides the actual data for the new student.
INSERT INTO students
(name, email, age, hometown, admission_date, phone)
VALUES
('Rahul Sharma', 'rahul@gmail.com', 20, 'Delhi', '2026-07-10', '9876543210');


-- 2. Insert 5 more students using a multi-row INSERT.

-- Multiple records can be inserted using a single INSERT statement.
-- Each set of values inside parentheses represents one student.
-- This is more efficient than executing separate INSERT statements.
INSERT INTO students
(name, email, age, hometown, admission_date, phone)
VALUES
('Priya Verma', 'priya@gmail.com', 19, 'Delhi', '2026-07-11', '9876543211'),
('Aman Gupta', 'aman@gmail.com', 21, 'Noida', '2026-07-12', '9876543212'),
('Sneha Singh', 'sneha@gmail.com', 20, 'Delhi', '2026-07-13', '9876543213'),
('Karan Mehta', 'karan@gmail.com', 22, 'Ghaziabad', '2026-07-14', '9876543214'),
('Anjali Jain', 'anjali@gmail.com', 18, 'Delhi', '2026-07-15', '9876543215');


-- 3. Insert at least 10 records into the marks table.
-- The records cover Maths, Science, and English.

-- student_id connects each marks record to a student.
-- subject stores the subject name.
-- score stores the marks obtained by the student.
-- Multiple records are inserted using one INSERT statement.
INSERT INTO marks
(student_id, subject, score)
VALUES
(1, 'Maths', 85),
(1, 'Science', 78),
(2, 'English', 90),
(2, 'Maths', 65),
(3, 'Science', 88),
(3, 'English', 75),
(4, 'Maths', 92),
(4, 'Science', 80),
(5, 'English', 55),
(5, 'Maths', 18),
(6, 'Science', 15),
(6, 'Maths', 45);


-- 4. Try inserting a duplicate email.

-- The email column has a UNIQUE constraint.
-- Therefore, inserting an email that already exists
-- will generate a duplicate key error.
--
-- Uncomment and execute separately to observe the error.
-- The following statement is intentionally commented out.

-- INSERT INTO students
-- (name, email, age, hometown, admission_date)
-- VALUES
-- ('Duplicate Student', 'rahul@gmail.com', 20, 'Delhi', '2026-08-01');


-- ============================================
-- TASK 2: UPDATE AND DELETE
-- ============================================

-- 1. Increase every Maths score by 5 marks.

-- UPDATE specifies the table whose records need modification.
-- SET specifies the new value for the score column.
-- score = score + 5 increases each existing score by 5.
-- WHERE ensures that only Maths records are updated.
UPDATE marks
SET score = score + 5
WHERE subject = 'Maths';


-- 2. Change the hometown of student_id = 2 to Noida.

-- SET changes the hometown column to Noida.
-- WHERE identifies the specific student to update.
-- Without WHERE, every student's hometown would be changed.
UPDATE students
SET hometown = 'Noida'
WHERE student_id = 2;


-- 3. Increase the age of all students from Delhi by 1.

-- age = age + 1 increases the existing age by one year.
-- WHERE selects only students whose hometown is Delhi.
UPDATE students
SET age = age + 1
WHERE hometown = 'Delhi';


-- 4. Delete the student with student_id = 6.

-- First, delete the student's marks records.
-- This is necessary because the marks table has a foreign key
-- referencing the students table.
-- Deleting the parent student first would violate the foreign key
-- constraint because related marks records still exist.
DELETE FROM marks
WHERE student_id = 6;


-- Now delete the student record from the students table.
-- Only the student whose student_id is 6 will be deleted.
DELETE FROM students
WHERE student_id = 6;


-- 5. Delete all marks below 20.

-- DELETE FROM removes records from a table.
-- WHERE score < 20 selects only records with scores below 20.
-- All matching records will be permanently deleted.
DELETE FROM marks
WHERE score < 20;


-- ============================================
-- VERIFY RESULTS
-- ============================================

-- SELECT * retrieves all columns and records from students.
SELECT * FROM students;

-- SELECT * retrieves all columns and records from marks.
SELECT * FROM marks;


-- ============================================
-- END OF DML TASKS
-- ============================================

