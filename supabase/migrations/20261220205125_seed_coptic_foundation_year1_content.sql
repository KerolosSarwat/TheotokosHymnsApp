-- Seed the first-year Bohairic Coptic starter curriculum.
-- Content is an initial teaching draft and should be reviewed by a Coptic-language instructor.
begin;
drop policy if exists "Public visitors read published lesson curriculum lessons" on public.lesson_curriculum_lessons;
create policy "Public visitors read published lesson curriculum lessons"
on public.lesson_curriculum_lessons for select to anon, authenticated
using (exists (
  select 1 from public.lesson_curricula c
  join public.lessons l on l.id = lesson_curriculum_lessons.lesson_id
  join public.subjects s on s.id = c.subject_id
  where c.id = lesson_curriculum_lessons.curriculum_id
    and c.is_published = true and l.is_published = true
    and l.subject_id = c.subject_id and s.is_active = true
    and (s.code in ('HYMNS','COPTIC') or exists (
      select 1 from public.class_stages cs
      where cs.class_id = c.class_id and cs.stage_id = l.stage_id and cs.is_active = true
    ))
));
with lesson_seed(source_key,term_code,lesson_order,title,description) as (
 values ('coptic-y1-t1-l1','first',1,'الحروف القبطية – المجموعة الأولى','التعرّف على الحروف من ألفا إلى ثيتا، شكل الحرف واسمه وصوته التقريبي.'),
('coptic-y1-t1-l2','first',2,'الحروف القبطية – المجموعة الثانية','التعرّف على مجموعة الحروف التالية والتدريب على تمييز أشكالها.'),
('coptic-y1-t1-l3','first',3,'الحروف القبطية – المجموعة الثالثة','استكمال الحروف ذات الأصل اليوناني ومراجعة أسمائها.'),
('coptic-y1-t1-l4','first',4,'مراجعة الحروف والكتابة','تدريبات تعرّف ونسخ ومقارنة بين الحروف الكبيرة والصغيرة.'),
('coptic-y1-t2-l1','second',1,'الحروف القبطية الخاصة','التعرّف على الحروف السبعة المضافة إلى الأبجدية القبطية.'),
('coptic-y1-t2-l2','second',2,'الحرف الكبير والصغير','تمييز شكل الحرف في صورته الكبيرة والصغيرة وكتابته.'),
('coptic-y1-t2-l3','second',3,'تكوين المقاطع الصوتية','ضم الحروف في مقاطع تدريبية قصيرة لتمهيد القراءة.'),
('coptic-y1-t2-l4','second',4,'قراءة كلمات قبطية شائعة','قراءة كلمات كنسية مألوفة مع معناها العربي ونطق تقريبي.'),
('coptic-y1-t3-l1','third',1,'مفردات من الكنيسة','التعرّف على مفردات كنسية متداولة وربطها بمعناها.'),
('coptic-y1-t3-l2','third',2,'عبارة كنسية قصيرة','قراءة العبارة كجزأين ثم قراءتها كاملة وفهم معناها.'),
('coptic-y1-t3-l3','third',3,'تدريب القراءة والكتابة','تطبيقات على تمييز الحروف وقراءة الكلمات ونسخها.'),
('coptic-y1-t3-l4','third',4,'مراجعة عامة للعام الأول','مراجعة تعليمية بالقراءة والتوصيل والنسخ دون درجات أو نجاح ورسوب.')
),
upserted_lessons as (
 insert into public.lessons(subject_id,stage_id,title,description,lesson_order,is_published,source_document_id,source_data)
 select 'b71b65a5-e628-4d4d-887b-951e959369a2'::uuid,
        '826b1f3a-7d41-41f5-bb8d-6be2b89db6d4'::uuid,
        title,description,lesson_order,true,source_key,
        jsonb_build_object('curriculum','Coptic Foundation Year 1','authoring_status','starter content drafted for app display and teacher review')
 from lesson_seed
 on conflict (source_document_id,stage_id) where source_document_id is not null
 do update set title=excluded.title,description=excluded.description,lesson_order=excluded.lesson_order,
               is_published=true,source_data=excluded.source_data,updated_at=now()
 returning id,source_document_id
)
insert into public.coptic_lesson_items(lesson_id,item_type,coptic_text,arabic_text,transliteration,pronunciation,description,display_order)
select l.id,i.item_type,i.coptic_text,i.arabic_text,i.transliteration,i.pronunciation,i.description,i.display_order
from (values ('coptic-y1-t1-l1',1,'letter','Ⲁ ⲁ','ألفا','Alpha','ألفا (A)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l1',2,'letter','Ⲃ ⲃ','فيتا','Vita','فيتا (V)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l1',3,'letter','Ⲅ ⲅ','جاما','Gamma','جاما (G)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l1',4,'letter','Ⲇ ⲇ','دلتا','Delta','دلتا (D)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l1',5,'letter','Ⲉ ⲉ','إي','Ei','إي (E)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l1',6,'letter','Ⲍ ⲍ','زيتا','Zeta','زيتا (Z)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l1',7,'letter','Ⲏ ⲏ','إيتا','Eta','إيتا (Ē)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l1',8,'letter','Ⲑ ⲑ','ثيتا','Theta','ثيتا (Th)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l2',1,'letter','Ⲓ ⲓ','يوتا','Iota','يوتا (I)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l2',2,'letter','Ⲕ ⲕ','كابا','Kappa','كابا (K)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l2',3,'letter','Ⲗ ⲗ','لافلا','Laula','لافلا (L)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l2',4,'letter','Ⲙ ⲙ','مي','Mi','مي (M)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l2',5,'letter','Ⲛ ⲛ','ني','Ni','ني (N)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l2',6,'letter','Ⲝ ⲝ','كسي','Ksi','كسي (X)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l2',7,'letter','Ⲟ ⲟ','أوميكرون','Omicron','أوميكرون (O)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l2',8,'letter','Ⲡ ⲡ','بي','Pi','بي (P)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l3',1,'letter','Ⲣ ⲣ','رو','Ro','رو (R)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l3',2,'letter','Ⲥ ⲥ','سيما','Sima','سيما (S)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l3',3,'letter','Ⲧ ⲧ','طاو','Tau','طاو (T)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l3',4,'letter','Ⲩ ⲩ','إبسلون','Epsilon','إبسلون (U)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l3',5,'letter','Ⲫ ⲫ','في','Phi','في (Ph)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l3',6,'letter','Ⲭ ⲭ','خي','Khi','خي (Kh)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l3',7,'letter','Ⲯ ⲯ','بسي','Psi','بسي (Ps)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l3',8,'letter','Ⲱ ⲱ','أوميغا','Oou','أوميغا (Ō)','اقرأ اسم الحرف ثم اكتبه؛ النطق تقريبي.'),
('coptic-y1-t1-l4',1,'activity','Ⲁ ⲁ','نشاط: صِل الحرف الكبير بالصغير.','A a','اقرأ الزوج ثم صِل الشكلين المتطابقين.','تدريب بصري.'),
('coptic-y1-t1-l4',2,'activity','Ⲃ ⲃ  Ⲅ ⲅ  Ⲇ ⲇ','نشاط: ابحث عن الحرف المختلف.','B b / G g / D d','حدّد الحرف الذي يختلف عن باقي المجموعة.','تدريب على التمييز.'),
('coptic-y1-t1-l4',3,'activity','Ⲓ ⲓ  Ⲙ ⲙ  Ⲟ ⲟ','نشاط: اقرأ ثم انسخ.','I / M / O','انسخ كل زوج ثلاث مرات مع الحفاظ على اتجاهه.','تدريب كتابة.'),
('coptic-y1-t1-l4',4,'activity','Ⲁ Ⲃ Ⲅ Ⲇ Ⲉ Ⲍ Ⲏ Ⲑ','مراجعة المجموعة الأولى.','Alpha إلى Theta','اقرأ أسماء الحروف بالترتيب ثم عشوائيًا.','التقييم بالملاحظة والتشجيع.'),
('coptic-y1-t2-l1',1,'letter','Ϣ ϣ','شاي','Shai','شاي (Sh)','من الحروف القبطية الخاصة؛ اقرأ الاسم واكتب الشكلين.'),
('coptic-y1-t2-l1',2,'letter','Ϥ ϥ','فاي','Fai','فاي (F)','من الحروف القبطية الخاصة؛ اقرأ الاسم واكتب الشكلين.'),
('coptic-y1-t2-l1',3,'letter','Ϧ ϧ','خاي','Khai','خاي (Kh)','من الحروف القبطية الخاصة؛ اقرأ الاسم واكتب الشكلين.'),
('coptic-y1-t2-l1',4,'letter','Ϩ ϩ','هوري','Hori','هوري (H)','من الحروف القبطية الخاصة؛ اقرأ الاسم واكتب الشكلين.'),
('coptic-y1-t2-l1',5,'letter','Ϫ ϫ','جانجا','Janja','جانجا (J)','من الحروف القبطية الخاصة؛ اقرأ الاسم واكتب الشكلين.'),
('coptic-y1-t2-l1',6,'letter','Ϭ ϭ','تشِيما','Chima','تشِيما (Ch)','من الحروف القبطية الخاصة؛ اقرأ الاسم واكتب الشكلين.'),
('coptic-y1-t2-l1',7,'letter','Ϯ ϯ','تي','Ti','تي (Ti)','من الحروف القبطية الخاصة؛ اقرأ الاسم واكتب الشكلين.'),
('coptic-y1-t2-l2',1,'letter','Ϣ ϣ','شاي الكبير والصغير','Shai','قارن الشكلين واكتبهما.','مراجعة.'),
('coptic-y1-t2-l2',2,'letter','Ϥ ϥ','فاي الكبير والصغير','Fai','قارن الشكلين واكتبهما.','مراجعة.'),
('coptic-y1-t2-l2',3,'letter','Ϧ ϧ','خاي الكبير والصغير','Khai','قارن الشكلين واكتبهما.','مراجعة.'),
('coptic-y1-t2-l2',4,'letter','Ϩ ϩ','هوري الكبير والصغير','Hori','قارن الشكلين واكتبهما.','مراجعة.'),
('coptic-y1-t2-l2',5,'letter','Ϫ ϫ','جانجا الكبير والصغير','Janja','قارن الشكلين واكتبهما.','مراجعة.'),
('coptic-y1-t2-l2',6,'letter','Ϭ ϭ','تشِيما الكبير والصغير','Chima','قارن الشكلين واكتبهما.','مراجعة.'),
('coptic-y1-t2-l2',7,'letter','Ϯ ϯ','تي الكبير والصغير','Ti','قارن الشكلين واكتبهما.','مراجعة.'),
('coptic-y1-t2-l3',1,'text','ⲙⲁ','مقطع تدريبي: ما','ma','اقرأ الحرفين متصلين.','مقطع للتدريب وليس كلمة مستقلة.'),
('coptic-y1-t2-l3',2,'text','ⲛⲁ','مقطع تدريبي: نا','na','اقرأ المقطع ببطء ثم بسرعة مناسبة.','مقطع للتدريب وليس كلمة مستقلة.'),
('coptic-y1-t2-l3',3,'text','ⲗⲁ','مقطع تدريبي: لا','la','لاحظ صوت الحرف الأول.','مقطع للتدريب وليس كلمة مستقلة.'),
('coptic-y1-t2-l3',4,'text','ⲣⲁ','مقطع تدريبي: را','ra','كرّر القراءة ثلاث مرات.','مقطع للتدريب وليس كلمة مستقلة.'),
('coptic-y1-t2-l3',5,'text','ⲥⲁ','مقطع تدريبي: سا','sa','قارن بين ⲥ وⲣ.','مقطع للتدريب وليس كلمة مستقلة.'),
('coptic-y1-t2-l3',6,'text','ⲧⲁ','مقطع تدريبي: تا','ta','اكتب المقطع بعد قراءته.','مقطع للتدريب وليس كلمة مستقلة.'),
('coptic-y1-t2-l4',1,'word','ⲁⲙⲏⲛ','آمين','Amen','آمين','لفظ كنسي شائع.'),
('coptic-y1-t2-l4',2,'word','ⲁⲗⲗⲏⲗⲟⲩⲓⲁ','هللويا','Alleluia','هللويا','تعبير تسبيح معروف.'),
('coptic-y1-t2-l4',3,'word','ⲭⲉⲣⲉ','افرحي / سلام','Khere','خيري (تقريبًا)','تحية يونانية مستخدمة في السياق القبطي.'),
('coptic-y1-t2-l4',4,'word','Ⲓⲏⲥⲟⲩⲥ','يسوع','Iesous','إيسوس','اسم السيد المسيح.'),
('coptic-y1-t2-l4',5,'word','Ⲙⲁⲣⲓⲁ','مريم','Maria','ماريا','اسم القديسة مريم.'),
('coptic-y1-t3-l1',1,'word','ⲉⲕⲕⲗⲏⲥⲓⲁ','الكنيسة','Ekklesia','إكليسيا','لفظ يوناني مستخدم في اللغة الكنسية.'),
('coptic-y1-t3-l1',2,'word','ⲕⲩⲣⲓⲉ','يا رب','Kyrie','كيريه','لفظ نداء للرب.'),
('coptic-y1-t3-l1',3,'word','ⲉⲗⲉⲏⲥⲟⲛ','ارحم','Eleison','إليسون','يأتي في العبارة الليتورجية: كيريي إليسون.'),
('coptic-y1-t3-l1',4,'word','ⲁⲙⲏⲛ','آمين','Amen','آمين','مراجعة كلمة سبق تعلمها.'),
('coptic-y1-t3-l1',5,'word','ⲁⲗⲗⲏⲗⲟⲩⲓⲁ','هللويا','Alleluia','هللويا','مراجعة كلمة التسبيح.'),
('coptic-y1-t3-l2',1,'phrase','ⲕⲩⲣⲓⲉ','يا رب','Kyrie','كيريه','الجزء الأول من العبارة.'),
('coptic-y1-t3-l2',2,'phrase','ⲉⲗⲉⲏⲥⲟⲛ','ارحم','Eleison','إليسون','الجزء الثاني من العبارة.'),
('coptic-y1-t3-l2',3,'phrase','ⲕⲩⲣⲓⲉ ⲉⲗⲉⲏⲥⲟⲛ','يا رب ارحم','Kyrie eleison','كيريه إليسون','عبارة ليتورجية معروفة، تُقرأ كوحدة واحدة.'),
('coptic-y1-t3-l2',4,'activity','ⲕⲩⲣⲓⲉ ⲉⲗⲉⲏⲥⲟⲛ','نشاط: رتّب جزأي العبارة ثم اقرأها.','Kyrie eleison','اقرأ كل جزء منفردًا ثم العبارة كاملة.','تدريب قراءة وفهم.'),
('coptic-y1-t3-l3',1,'activity','Ⲁ Ⲃ Ⲅ Ⲇ Ⲉ','تعرّف على الحروف.','A B G D E','سمّ كل حرف دون النظر إلى الدرس السابق.','مراجعة.'),
('coptic-y1-t3-l3',2,'activity','Ϣ Ϥ Ϧ Ϩ Ϫ Ϭ Ϯ','تعرّف على الحروف الخاصة.','Sh F Kh H J Ch Ti','اقرأ أسماء الحروف الخاصة بالترتيب.','مراجعة.'),
('coptic-y1-t3-l3',3,'activity','ⲁⲙⲏⲛ  ⲭⲉⲣⲉ','اقرأ كلمتين مألوفتين.','Amen / Khere','اقرأ ثم اكتب الكلمتين من الذاكرة.','مراجعة.'),
('coptic-y1-t3-l3',4,'activity','Ⲓⲏⲥⲟⲩⲥ  Ⲙⲁⲣⲓⲁ','اقرأ الاسمين.','Iesous / Maria','اقرأ كل اسم واربطه بمعناه العربي.','مراجعة.'),
('coptic-y1-t3-l4',1,'activity','Ⲁ ⲁ  Ⲃ ⲃ  Ϣ ϣ','مراجعة الحروف.','Alphabet review','اعرض الحروف على الطالب واطلب منه تسميتها.','ملاحظة التقدم دون درجات.'),
('coptic-y1-t3-l4',2,'activity','ⲙⲁ  ⲛⲁ  ⲗⲁ','مراجعة المقاطع.','ma / na / la','اقرأ المقاطع ثم اطلب من الطالب نسخها.','ملاحظة التقدم دون درجات.'),
('coptic-y1-t3-l4',3,'activity','ⲁⲙⲏⲛ  ⲁⲗⲗⲏⲗⲟⲩⲓⲁ','مراجعة الكلمات.','Amen / Alleluia','اقرأ الكلمات واربطها بالمعنى.','ملاحظة التقدم دون درجات.'),
('coptic-y1-t3-l4',4,'activity','ⲕⲩⲣⲓⲉ ⲉⲗⲉⲏⲥⲟⲛ','النشاط الختامي.','Kyrie eleison','اقرأ العبارة كاملة واشرح معناها بالعربية.','تشجيع الطالب على القراءة بثقة.')) as i(source_key,display_order,item_type,coptic_text,arabic_text,transliteration,pronunciation,description)
join upserted_lessons l on l.source_document_id=i.source_key
on conflict (lesson_id,display_order) do update
set item_type=excluded.item_type,coptic_text=excluded.coptic_text,arabic_text=excluded.arabic_text,
    transliteration=excluded.transliteration,pronunciation=excluded.pronunciation,description=excluded.description;
with lesson_map(source_key,term_code,lesson_order) as (
 values ('coptic-y1-t1-l1','first',1),('coptic-y1-t1-l2','first',2),('coptic-y1-t1-l3','first',3),('coptic-y1-t1-l4','first',4),('coptic-y1-t2-l1','second',1),('coptic-y1-t2-l2','second',2),('coptic-y1-t2-l3','second',3),('coptic-y1-t2-l4','second',4),('coptic-y1-t3-l1','third',1),('coptic-y1-t3-l2','third',2),('coptic-y1-t3-l3','third',3),('coptic-y1-t3-l4','third',4)
)
insert into public.lesson_curriculum_lessons(curriculum_id,lesson_id,display_order)
select c.id,l.id,m.lesson_order from lesson_map m
join public.lessons l on l.source_document_id=m.source_key
join public.lesson_curricula c on c.term_code=m.term_code
 and c.subject_id='b71b65a5-e628-4d4d-887b-951e959369a2'::uuid
 and c.curriculum_year_id='65ebadc0-8489-42e5-b7b1-233bf014c61a'::uuid
on conflict (curriculum_id,lesson_id) do update set display_order=excluded.display_order;
update public.lesson_curricula set is_published=true,updated_at=now()
where subject_id='b71b65a5-e628-4d4d-887b-951e959369a2'::uuid
  and curriculum_year_id='65ebadc0-8489-42e5-b7b1-233bf014c61a'::uuid
  and class_id in (select id from public.classes where is_active=true);
commit;
