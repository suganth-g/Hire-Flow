-- Seed default roles
INSERT INTO roles (name, description) VALUES
    ('ADMIN', 'System administrator with full access'),
    ('STUDENT', 'Candidate / Student taking assessments and interviews'),
    ('INTERVIEWER', 'Technical interviewer conducting interviews and evaluations'),
    ('RECRUITER', 'Recruiter managing pipelines, assessments, and interviews');

-- Seed sample coding assessments
INSERT INTO assessments (title, description, difficulty, topic, duration_minutes, supported_languages, status) VALUES
    ('Two Sum & Array Hashing', 'Evaluate algorithmic problem solving with hash maps and array traversal.', 'EASY', 'Arrays & Hashing', 45, 'Java,Python,C,C++,JavaScript', 'PUBLISHED'),
    ('LRU Cache Implementation', 'Design and implement a Least Recently Used (LRU) cache with O(1) operations.', 'MEDIUM', 'Data Structures', 60, 'Java,Python,C++,JavaScript', 'PUBLISHED'),
    ('Distributed Rate Limiter', 'Implement a sliding window rate limiter for high-throughput API gateways.', 'HARD', 'System Design', 75, 'Java,Python,C++', 'PUBLISHED');

-- Seed sample questions
INSERT INTO questions (assessment_id, title, description, input_example, output_example, constraints, points, order_index) VALUES
    (1, 'Two Sum', 'Given an array of integers nums and an integer target, return indices of the two numbers such that they add up to target.', 'nums = [2,7,11,15], target = 9', '[0,1]', '2 <= nums.length <= 10^4', 100, 1),
    (2, 'LRU Cache', 'Implement the LRUCache class with get(key) and put(key, value) in O(1) average time complexity.', '["LRUCache", "put", "put", "get"]', '[null, null, null, 1]', '1 <= capacity <= 3000', 150, 1),
    (3, 'Sliding Window Rate Limiter', 'Design a thread-safe sliding window rate limiter that allows at most K requests per T seconds.', 'K = 3, T = 10, requests = [1, 2, 5, 11]', '[true, true, true, true]', '1 <= K <= 10^5', 200, 1);

-- Seed sample test cases
INSERT INTO test_cases (question_id, input_data, expected_output, is_sample, weight) VALUES
    (1, '[2,7,11,15]\n9', '[0,1]', TRUE, 1),
    (1, '[3,2,4]\n6', '[1,2]', FALSE, 1),
    (2, '2\nput 1 1\nput 2 2\nget 1', '1', TRUE, 1),
    (3, '3 10\n1 2 5 11', 'true true true true', TRUE, 1);
