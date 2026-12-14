-- Phase 3: Advanced Coding Engine & Secure Execution Platform

CREATE TABLE coding_languages (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    monaco_id VARCHAR(50) NOT NULL,
    judge0_id INT NOT NULL,
    version VARCHAR(50) NOT NULL,
    default_template TEXT NOT NULL,
    time_limit_ms INT NOT NULL DEFAULT 2000,
    memory_limit_kb INT NOT NULL DEFAULT 262144,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE coding_problems (
    id BIGSERIAL PRIMARY KEY,
    slug VARCHAR(150) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    constraints TEXT,
    input_format TEXT,
    output_format TEXT,
    examples TEXT,
    hints TEXT,
    editorial TEXT,
    time_complexity VARCHAR(100),
    space_complexity VARCHAR(100),
    time_limit_ms INT NOT NULL DEFAULT 2000,
    memory_limit_kb INT NOT NULL DEFAULT 262144,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE problem_topics (
    id BIGSERIAL PRIMARY KEY,
    problem_id BIGINT NOT NULL REFERENCES coding_problems(id) ON DELETE CASCADE,
    topic VARCHAR(80) NOT NULL
);

CREATE INDEX idx_problem_topics_problem ON problem_topics(problem_id);
CREATE INDEX idx_problem_topics_topic ON problem_topics(topic);

CREATE TABLE problem_test_cases (
    id BIGSERIAL PRIMARY KEY,
    problem_id BIGINT NOT NULL REFERENCES coding_problems(id) ON DELETE CASCADE,
    input_data TEXT NOT NULL,
    expected_output TEXT NOT NULL,
    is_public BOOLEAN NOT NULL DEFAULT TRUE,
    weight INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_problem_test_cases_problem ON problem_test_cases(problem_id);

CREATE TABLE code_submissions (
    id BIGSERIAL PRIMARY KEY,
    problem_id BIGINT NOT NULL REFERENCES coding_problems(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    language_id BIGINT NOT NULL REFERENCES coding_languages(id),
    source_code TEXT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    verdict VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    score INT NOT NULL DEFAULT 0,
    passed_cases INT NOT NULL DEFAULT 0,
    total_cases INT NOT NULL DEFAULT 0,
    execution_time_ms BIGINT DEFAULT 0,
    memory_used_kb BIGINT DEFAULT 0,
    compile_output TEXT,
    stderr TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_code_submissions_user ON code_submissions(user_id);
CREATE INDEX idx_code_submissions_problem ON code_submissions(problem_id);

CREATE TABLE execution_jobs (
    id BIGSERIAL PRIMARY KEY,
    submission_id BIGINT REFERENCES code_submissions(id) ON DELETE CASCADE,
    worker_id VARCHAR(100),
    status VARCHAR(40) NOT NULL DEFAULT 'QUEUED',
    started_at TIMESTAMP WITH TIME ZONE,
    finished_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE execution_results (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL REFERENCES execution_jobs(id) ON DELETE CASCADE,
    stdout TEXT,
    stderr TEXT,
    compile_output TEXT,
    exit_code INT,
    execution_time_ms BIGINT DEFAULT 0,
    memory_used_kb BIGINT DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE submission_test_results (
    id BIGSERIAL PRIMARY KEY,
    submission_id BIGINT NOT NULL REFERENCES code_submissions(id) ON DELETE CASCADE,
    test_case_id BIGINT NOT NULL REFERENCES problem_test_cases(id) ON DELETE CASCADE,
    status VARCHAR(40) NOT NULL,
    actual_output TEXT,
    error_message TEXT,
    execution_time_ms BIGINT DEFAULT 0,
    memory_used_kb BIGINT DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE contests (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    start_time TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'UPCOMING',
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE contest_problems (
    id BIGSERIAL PRIMARY KEY,
    contest_id BIGINT NOT NULL REFERENCES contests(id) ON DELETE CASCADE,
    problem_id BIGINT NOT NULL REFERENCES coding_problems(id) ON DELETE CASCADE,
    points INT NOT NULL DEFAULT 100,
    order_index INT NOT NULL DEFAULT 0
);

CREATE TABLE contest_registrations (
    id BIGSERIAL PRIMARY KEY,
    contest_id BIGINT NOT NULL REFERENCES contests(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    registered_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (contest_id, user_id)
);

CREATE TABLE contest_submissions (
    id BIGSERIAL PRIMARY KEY,
    contest_id BIGINT NOT NULL REFERENCES contests(id) ON DELETE CASCADE,
    submission_id BIGINT NOT NULL REFERENCES code_submissions(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    points_awarded INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE contest_rankings (
    id BIGSERIAL PRIMARY KEY,
    contest_id BIGINT NOT NULL REFERENCES contests(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    total_points INT NOT NULL DEFAULT 0,
    problems_solved INT NOT NULL DEFAULT 0,
    penalty_seconds BIGINT NOT NULL DEFAULT 0,
    rank_position INT NOT NULL DEFAULT 0,
    UNIQUE (contest_id, user_id)
);

CREATE TABLE user_problem_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    problem_id BIGINT NOT NULL REFERENCES coding_problems(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL DEFAULT 'ATTEMPTED',
    best_score INT NOT NULL DEFAULT 0,
    attempts INT NOT NULL DEFAULT 1,
    last_submitted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, problem_id)
);

CREATE TABLE user_coding_streaks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    current_streak INT NOT NULL DEFAULT 0,
    longest_streak INT NOT NULL DEFAULT 0,
    last_active_date DATE
);

CREATE TABLE plagiarism_reports (
    id BIGSERIAL PRIMARY KEY,
    problem_id BIGINT NOT NULL REFERENCES coding_problems(id) ON DELETE CASCADE,
    submission_a_id BIGINT NOT NULL REFERENCES code_submissions(id) ON DELETE CASCADE,
    submission_b_id BIGINT NOT NULL REFERENCES code_submissions(id) ON DELETE CASCADE,
    similarity_score DOUBLE PRECISION NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW',
    reviewer_notes TEXT,
    reviewed_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Seed Supported Languages
INSERT INTO coding_languages (name, monaco_id, judge0_id, version, default_template) VALUES
('Java', 'java', 62, 'OpenJDK 17', 'import java.util.*;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        // Write your solution here\n    }\n}'),
('Python', 'python', 71, 'Python 3.11', 'import sys\n\ndef solve():\n    # Write your solution here\n    pass\n\nif __name__ == "__main__":\n    solve()'),
('C', 'c', 50, 'GCC 12', '#include <stdio.h>\n\nint main() {\n    // Write your solution here\n    return 0;\n}'),
('C++', 'cpp', 54, 'G++ 12', '#include <iostream>\nusing namespace std;\n\nint main() {\n    // Write your solution here\n    return 0;\n}'),
('JavaScript', 'javascript', 63, 'Node.js 20', 'const fs = require("fs");\nconst input = fs.readFileSync(0, "utf8").trim();\n// Write your solution here\nconsole.log(input);'),
('TypeScript', 'typescript', 74, 'TypeScript 5.x', 'import * as fs from "fs";\nconst input: string = fs.readFileSync(0, "utf8").trim();\n// Write your solution here\nconsole.log(input);');

-- Seed DSA Problems
INSERT INTO coding_problems (slug, title, description, difficulty, constraints, input_format, output_format, examples, hints, editorial, time_complexity, space_complexity) VALUES
('two-sum', 'Two Sum', 'Given an array of integers nums and an integer target, return the 0-based indices of the two numbers such that they add up to target.', 'EASY', '2 <= nums.length <= 10^4', 'First line: space-separated integers. Second line: target integer.', 'Two space-separated indices.', 'Input:\n2 7 11 15\n9\nOutput:\n0 1', 'Use a hash map to store seen values and their indices.', 'Iterate once, checking if target - nums[i] exists in the map.', 'O(n)', 'O(n)'),
('valid-parentheses', 'Valid Parentheses', 'Given a string s containing just the characters (, ), {, }, [ and ], determine if the input string is valid.', 'EASY', '1 <= s.length <= 10^4', 'Single line string s.', 'true or false', 'Input:\n()[]{}\nOutput:\ntrue', 'Use a stack to match opening and closing brackets.', 'Push opening brackets onto a stack; pop and verify on closing brackets.', 'O(n)', 'O(n)'),
('longest-increasing-subsequence', 'Longest Increasing Subsequence', 'Given an integer array nums, return the length of the longest strictly increasing subsequence.', 'MEDIUM', '1 <= nums.length <= 2500', 'Space-separated integers.', 'Single integer representing LIS length.', 'Input:\n10 9 2 5 3 7 101 18\nOutput:\n4', 'Consider patience sorting with binary search.', 'Maintain a tails array and use binary search to achieve O(n log n).', 'O(n log n)', 'O(n)'),
('merge-k-sorted-lists', 'Merge K Sorted Arrays', 'Given k sorted integer arrays, merge them into one sorted array.', 'HARD', '1 <= k <= 1000', 'First line: k. Next k lines: space-separated sorted integers.', 'Space-separated merged sorted integers.', 'Input:\n3\n1 4 5\n1 3 4\n2 6\nOutput:\n1 1 2 3 4 4 5 6', 'Use a min-heap (priority queue).', 'Push the first element of each array into a min-heap and pop/push.', 'O(N log k)', 'O(k)');

INSERT INTO problem_topics (problem_id, topic) VALUES
(1, 'Arrays'), (1, 'Hashing'),
(2, 'Strings'), (2, 'Stacks'),
(3, 'Dynamic Programming'), (3, 'Searching'),
(4, 'Heaps'), (4, 'Sorting');

INSERT INTO problem_test_cases (problem_id, input_data, expected_output, is_public, weight) VALUES
(1, '2 7 11 15\n9', '0 1', TRUE, 1),
(1, '3 2 4\n6', '1 2', FALSE, 1),
(2, '()[]{}', 'true', TRUE, 1),
(2, '(]', 'false', FALSE, 1),
(3, '10 9 2 5 3 7 101 18', '4', TRUE, 1),
(4, '3\n1 4 5\n1 3 4\n2 6', '1 1 2 3 4 4 5 6', TRUE, 1);

-- Seed Sample Contest
INSERT INTO contests (title, description, start_time, end_time, status) VALUES
('HireFlow Weekly Challenge #1', 'Compete on 3 curated algorithmic problems across Arrays, Stacks, and DP.', '2026-12-01T00:00:00Z', '2026-12-31T23:59:59Z', 'ACTIVE');

INSERT INTO contest_problems (contest_id, problem_id, points, order_index) VALUES
(1, 1, 100, 1),
(1, 2, 100, 2),
(1, 3, 200, 3);
