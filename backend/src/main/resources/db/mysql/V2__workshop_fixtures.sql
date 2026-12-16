INSERT INTO factory VALUES (1, '智能控制器示范工厂');
INSERT INTO workshop VALUES (1,1,'A车间'),(2,1,'B车间');
INSERT INTO app_role VALUES ('ADMIN','平台管理员'),('PLANNER','计划员'),('QUALITY','质检员'),('REPAIR','维修员'),('SUPERVISOR','车间主管');
INSERT INTO device(code,name,workshop_id,station) VALUES
  ('A01','功能测试台',1,'功能测试工位'),('B01','功能测试台',2,'功能测试工位');
