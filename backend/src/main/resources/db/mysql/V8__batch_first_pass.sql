CREATE VIEW batch_first_pass AS
SELECT o.code, o.batch, o.workshop_id, count(i.id) AS inspected,
       count(CASE WHEN i.passed THEN 1 END) AS first_passed,
       100.0 * count(CASE WHEN i.passed THEN 1 END) / NULLIF(count(i.id), 0) AS first_pass_rate
FROM production_order o LEFT JOIN board b ON b.order_code=o.code
LEFT JOIN inspection i ON i.sn=b.sn AND i.seq=1
GROUP BY o.code;
