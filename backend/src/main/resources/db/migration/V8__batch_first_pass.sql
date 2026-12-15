CREATE VIEW batch_first_pass AS
SELECT o.code, o.batch, o.workshop_id, count(i.id) AS inspected,
       count(i.id) FILTER (WHERE i.passed) AS "firstPassed",
       100.0 * count(i.id) FILTER (WHERE i.passed) / NULLIF(count(i.id), 0) AS "firstPassRate"
FROM production_order o LEFT JOIN board b ON b.order_code=o.code
LEFT JOIN inspection i ON i.sn=b.sn AND i.seq=1
GROUP BY o.code;
