const fs=require('node:fs'),cp=require('node:child_process'),crypto=require('node:crypto'),net=require('node:net'),assert=require('node:assert/strict');
const db='educore_tmp_'+crypto.randomBytes(8).toString('hex'),dir='src/main/resources/db/migration/';
function sql(input){const r=cp.spawnSync(process.env.MYSQL_BIN || 'mysql',['-h127.0.0.1','-uroot','--default-character-set=utf8mb4','-BN'],{input,encoding:'utf8'});if(r.status)throw Error(r.stderr);return r.stdout.trim()}
(async()=>{let app;try{
assert.ok(process.env.MYSQL_PWD);for(const f of ['01_crear_tablas.sql','02_cargar_ejemplos.sql']){const script=fs.readFileSync(dir+f,'utf8').replaceAll('educore_sge',db);assert.ok(script.includes('USE '+db+';'));sql(script)}
const [tenant,room,sub,year]=sql('USE '+db+";SELECT t.id,c.id,s.id,p.academic_year FROM tenants t JOIN institution_classrooms_config c ON c.tenant_id=t.id JOIN academic_subjects s ON s.tenant_id=t.id JOIN school_profiles p ON p.tenant_id=t.id WHERE t.education_level='SECUNDARIA' LIMIT 1").split('\t');
const probe=net.createServer();await new Promise(ok=>probe.listen(0,'127.0.0.1',ok));const port=probe.address().port;await new Promise(ok=>probe.close(ok));
const log=fs.openSync('target/qa-calendar-tasks.log','w');
app=cp.spawn('java',['-jar','target/educore-sge-backend-0.0.1-SNAPSHOT.jar','--server.address=127.0.0.1','--server.port='+port,'--spring.profiles.active=test','--spring.datasource.url=jdbc:mysql://localhost:3306/'+db+'?useSSL=false&allowPublicKeyRetrieval=true','--spring.datasource.username=root','--spring.flyway.enabled=false','--spring.jpa.hibernate.ddl-auto=none','--educore.gmail.enabled=false','--educore.bootstrap.director-email=','--educore.bootstrap.director-password=','--educore.directorship.directory=target/'+db],{windowsHide:true,stdio:['ignore',log,log],env:{...process.env,SPRING_DATASOURCE_PASSWORD:process.env.MYSQL_PWD}});
const base='http://127.0.0.1:'+port+'/api/v1';for(let i=0;i<100;i++){if((await fetch(base+'/public/institutions').catch(()=>null))?.ok)break;if(app.exitCode!==null)throw Error('Error de inicio');await new Promise(ok=>setTimeout(ok,350))}
async function call(path,method='GET',body,token,status=200){const multipart=body instanceof FormData;const res=await fetch(base+path,{method,headers:{'X-Institution-Id':tenant,...(token?{Authorization:'Bearer '+token}:{}),...(!multipart?{'Content-Type':'application/json'}:{})},body:multipart?body:JSON.stringify(body)});assert.equal(res.status,status,method+' '+path+' '+(res.ok?'':await res.text()));return res.ok ? res.text() : ""}
const login=async email=>JSON.parse(await call('/auth/login','POST',{institutionId:tenant,email,password:'Demo-EduCore-2026!'})).token;
const admin=await login('administracion.secundaria@onceunidos.example'),teacher=await login('docente.secundaria@onceunidos.example');
const endpointSchedule='/class-schedules';
const [option]=JSON.parse(await call(endpointSchedule+'/options?classroomId='+room,'GET',undefined,admin));
assert.ok(option.teacherId && option.subjectId);
const payload={classroomId:room,...option,teacherName:'Otro',subject:'Otra',dayOfWeek:2,startTime:'10:00',endTime:'11:00'};
const schedule=JSON.parse(await call(endpointSchedule,'POST',payload,admin));
assert.equal(schedule.teacherName,option.teacherName);assert.equal(schedule.subject,option.subject);
await call(endpointSchedule,'POST',{...payload,teacherId:'wrong'},admin,400);
const tutor=await login('tutor.secundaria@onceunidos.example');
const dni=sql("USE "+db+";SELECT document_number FROM students WHERE tenant_id='"+tenant+"' LIMIT 1");
const student=JSON.parse(await call('/auth/student-account/login','POST',{institutionId:tenant,dni,password:'Demo-EduCore-2026!'})).token;
sql("USE "+db+";INSERT INTO class_schedules (id,tenant_id,classroom_id,teacher_id,subject_id,subject,teacher_name,day_of_week,start_time,end_time,valid_from,valid_until) SELECT UUID(),tenant_id,UUID(),teacher_id,subject_id,subject,teacher_name,day_of_week,start_time,end_time,valid_from,valid_until FROM class_schedules WHERE id='"+schedule.id+"'");
for(const [name,user] of Object.entries({teacher,tutor,student})){
const list=JSON.parse(await call(endpointSchedule,'GET',undefined,user));
assert.ok(list.some(x=>x.id===schedule.id),name);assert.ok(list.every(x=>x.classroomId===room),name);
await call(endpointSchedule,'POST',payload,user,403);
await call(endpointSchedule+'/exceptions','GET',undefined,user);
await call('/classrooms-config','GET',undefined,user);
console.log(name,'horario propio y solo lectura OK');
}
const space='/classroom-spaces/'+year+'/'+room+'/'+sub;
function form(title,kind='TASK'){const f=new FormData();f.set('data',new Blob([JSON.stringify({kind,title,body:'Consigna'})],{type:'application/json'}),'data.json');return f}
await call(space+'/materials','POST',form('Prueba de edición'),teacher,201);const board=async()=>JSON.parse(await call(space+'/board','GET',undefined,teacher)).materials;
const task=(await board()).find(m=>m.title==='Prueba de edición'),url=space+'/materials/'+task.id;
await call(url,'PUT',form('Título nuevo'),teacher);assert.ok((await board()).some(m=>m.id===task.id&&m.title==='Título nuevo'));await call(url,'DELETE',undefined,admin,403);
sql('USE '+db+";UPDATE auth_users SET must_change_password=FALSE WHERE role='DIRECTOR'");
const [,email,password]=fs.readFileSync(dir+'02_cargar_ejemplos.sql','utf8').match(/^-- Dirección de Secundario: (\S+) \/ (\S+)/m);
const director=JSON.parse(await call('/auth/login','POST',{institutionId:tenant,email,password})).token;
const hist=async()=>JSON.parse(await call(space+'/edit-history','GET',undefined,director));
for(const user of [teacher,admin])await call(space+'/edit-history','GET',undefined,user,403);
await call(url,'PUT',form('Título nuevo'),teacher);
const rows=(await hist()).filter(x=>x.postId===task.id);assert.equal(rows.length,1);assert.ok(rows[0].editor);assert.deepEqual(JSON.parse(rows[0].changes).title,['Prueba de edición','Título nuevo']);
console.log('Historial director OK, roles y edición sin cambios OK');
const graded=(await board()).find(m=>m.kind==='TASK'&&m.id!==task.id);await call(space+'/materials/'+graded.id,'DELETE',undefined,teacher,409);
await call(url,'DELETE',undefined,teacher);assert.ok(!(await board()).some(m=>m.id===task.id));console.log('Horario guardado con vigencia. Tarea creada, editada y eliminada. Permisos y entregas protegidos.');
await call(space+'/materials','POST',form('Aviso de prueba','NOTICE'),teacher,201);
const notice=(await board()).find(m=>m.title==='Aviso de prueba');const noticeUrl=space+'/materials/'+notice.id;
await call(noticeUrl,'PUT',form('Aviso actualizado','NOTICE'),teacher);
assert.ok((await board()).some(m=>m.id===notice.id&&m.title==='Aviso actualizado'));
assert.ok((await hist()).some(x=>x.postId===notice.id));await call(noticeUrl,'DELETE',undefined,teacher);assert.ok(!(await board()).some(m=>m.id===notice.id));console.log('Aviso publicado, editado y eliminado.');
const events=(await hist()).filter(e=>JSON.parse(e.changes).action==='DELETE');
assert.equal(events.length,2);
for(const [id,title] of [[task.id,'Título nuevo'],[notice.id,'Aviso actualizado']]){
const ev=events.find(e=>e.postId===id);assert.ok(ev.editor&&Date.parse(ev.editedAt));assert.equal(JSON.parse(ev.changes).title,title);}
assert.ok(!(events.some(e=>e.postId===graded.id)));console.log('Eliminaciones y rechazo verificados');
const endpoint='/classroom-spaces/history';
for(const user of [admin,teacher])await call(endpoint,'GET',undefined,user,403);
const globalRows=JSON.parse(await call(endpoint,'GET',undefined,director));
assert.equal(globalRows.length,4);
assert.equal(globalRows.filter(r=>r.deleted).length,2);
for(const r of globalRows){
assert.ok(r.room&&r.subject&&r.editor&&r.editorId&&r.title);
const detail=JSON.parse(await call(endpoint+'/'+r.id,'GET',undefined,director));
assert.equal(r.title,r.deleted?detail.title:detail.title[1]);
}
await call(endpoint+'/'+globalRows[0].id,'GET',undefined,teacher,403);
console.log('Historial global y detalles OK');
const path='/spreadsheet/attendance';
await call(path,'GET',undefined,teacher,403);
for(const role of [director,admin]){
const data=JSON.parse(await call(path,'GET',undefined,role));
assert.ok(data.length && data.every(a=>a.year && a.id && Number.isFinite(a.total)));
}
console.log('Asistencias para Excel OK');
const act='/auth/activity',getAct=async(s,t)=>JSON.parse(await call(act+s,'GET',undefined,t));
await call(act+'/audit','GET',undefined,admin,403);
assert.ok((await getAct('/audit',director)).length);
const news=await getAct('',student);assert.ok(news.length);
await call(act+'/read','PUT',[news[0].id],student);
assert.ok((await getAct('',student))[0].seen);
assert.ok(!(await getAct('',tutor))[0].seen);
assert.ok((await getAct('/sessions',director)).some(s=>s.isCurrent));
await call(act+'/sessions/others','DELETE',undefined,director);
assert.equal((await getAct('/sessions',director)).length,1);
console.log('Actividad OK');
const statistics=async token=>JSON.parse(await call('/auth/statistics','GET',undefined,token));
const family=await statistics(tutor);
assert.ok(family.rows.length);
for(const row of family.rows) assert.equal(row.paid+row.overdue+row.pending+row.future,11);
assert.equal((await statistics(student)).rows.length,1);
assert.ok((await statistics(student)).rows[0].paid==null);
assert.ok((await statistics(teacher)).rows.length===0);
assert.ok((await statistics(admin)).rows.length>=family.rows.length);
assert.ok((await statistics(director)).rows.length>=family.rows.length);
console.log('Estadísticas por rol OK');
const feesUrl='/students/'+family.rows[0].id+'/fees';
const readFees=async()=>JSON.parse(await call(feesUrl+'?academicYear='+year,'GET',undefined,director));
const [first,second]=await readFees();
const payment=f=>({monthNumber:f.monthNumber,revision:f.paymentRevision,paid:f.status!=='PAID'});
const payUrl=feesUrl+'/payments?academicYear='+year;
const race=await Promise.all([director,admin].map(async token=>{
  const res=await fetch(base+payUrl,{method:'PUT',headers:{'X-Institution-Id':tenant,
    Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify([payment(first)])});
  await res.text();
  return res.status;
}));
assert.deepEqual(race.sort(),[200,409]);
await call(payUrl,'PUT',[payment(second),payment(first)],director,409);
const after=await readFees();
assert.equal(after[0].paymentRevision,first.paymentRevision+1);
assert.equal(after[1].paymentRevision,second.paymentRevision);
await call(payUrl,'PUT',[payment(second)],admin);
assert.equal((await readFees())[1].paymentRevision,second.paymentRevision+1);
console.log('Concurrencia de cuotas y reversión del lote OK');
const draft='/auth/activity/draft/'+year+'/'+room+'/'+sub+'/root';
const note={kind:'TASK',title:'Borrador',body:'Prueba',resourceUrl:'',dueDate:null};
await call(draft,'PUT',note,teacher);
assert.deepEqual(JSON.parse(await call(draft,'GET',undefined,teacher)),[note]);
await call(draft,'GET',undefined,student,403);
await call(draft,'PUT',note,admin,403);
await call(draft,'DELETE',undefined,teacher);
assert.deepEqual(JSON.parse(await call(draft,'GET',undefined,teacher)),[]);
console.log('Borrador privado OK');

// Dos formularios con la misma versión. La segunda edición nunca debe sobrescribir la primera.
{
  const get=async(path,token=director)=>JSON.parse(await call(path,'GET',undefined,token));
  const change=async(path,original,fields,token=director)=>{
    assert.ok(Number.isInteger(original.editVersion),path);
    const updated=JSON.parse(await call(path,'PUT',{...original,...fields},token));
    assert.ok(updated.editVersion>original.editVersion,path+' debe avanzar la versión');
    await call(path,'PUT',original,token,409);
    return updated;
  };
  const studentPath='/students/'+family.rows[0].id;
  const pupil=await get(studentPath);
  delete pupil.tutorAssignments;
  const assignments=pupil.tutors.map((t,i)=>({tutorId:t.id,isPrimary:i===0}));
  delete pupil.tutors;
  const edited=await change(studentPath,pupil,{firstName:'Martina',tutorAssignments:assignments});
  await call(studentPath,'PUT',{...edited,firstName:'Importante',tutorAssignments:[]},director,400);
  assert.equal((await get(studentPath)).firstName,'Martina');
  console.log('Alumno y tutores en una transacción OK');
  const relative=(await get('/tutors')).find(t=>t.id===assignments[0].tutorId);
  await change('/tutors/'+relative.id,relative,{firstName:'Estela'});
  console.log('Ficha de tutor OK');
  const self=await get('/profile/staff',teacher);
  const staffPath='/institution/staff/'+self.id;
  const staffRecord=await get(staffPath);
  await change('/profile/staff',self,{firstName:'Teresa'},teacher);
  await call(staffPath,'PUT',staffRecord,director,409);
  await change(staffPath,await get(staffPath),{firstName:'Elena'});
  console.log('Personal y Mi perfil OK');
  const school='/institution/profile';
  const original=(await get(school)).profile;
  const ticket=JSON.parse(await call(school+'/tickets','POST',{reason:'Revisión de contacto',proposedData:original},admin));
  await change(school,original,{city:'Mar del Plata Centro'});
  await call(school+'/tickets/'+ticket.id+'/resolve?approve=true','POST',{},director,409);
  assert.equal((await get(school)).profile.city,'Mar del Plata Centro');
  console.log('Configuración y aprobación desactualizada OK');
  async function simultaneous(path,original,field,values){
    const results=await Promise.all([director,admin].map(async(token,i)=>{
      const response=await fetch(base+path,{method:'PUT',headers:{'X-Institution-Id':tenant,
        Authorization:'Bearer '+token,'Content-Type':'application/json'},
        body:JSON.stringify({...original,[field]:values[i]})});
      const json=await response.json();
      return {status:response.status,code:json.code,value:values[i]};
    }));
    assert.deepEqual(results.map(r=>r.status).sort(),[200,409],path);
    assert.equal(results.find(r=>r.status===409).code,'STALE_RECORD',path);
    const stored=await get(path==='/tutors/'+relative.id?'/tutors':path);
    const current=Array.isArray(stored)?stored.find(t=>t.id===relative.id):stored.profile??stored;
    assert.equal(current[field],results.find(r=>r.status===200).value);
  }
  const latestPupil=await get(studentPath);
  delete latestPupil.tutors;
  await simultaneous(studentPath,{...latestPupil,tutorAssignments:assignments},'firstName',['Mara','Ana']);
  await simultaneous('/tutors/'+relative.id,(await get('/tutors')).find(t=>t.id===relative.id),'firstName',['Sara','Rosa']);
  await simultaneous(staffPath,await get(staffPath),'firstName',['Clara','Lucia']);
  await simultaneous(school,(await get(school)).profile,'city',['Centro','Norte']);
  console.log('Cuatro ediciones simultáneas de Dirección y Administración OK');
}
// Ensayo de recuperación limitado al esquema efímero de esta prueba.
const restored=db+'_restore';
const dump=cp.spawnSync(process.env.DUMP_BIN || 'mysqldump',
  ['-h127.0.0.1','-uroot','--single-transaction','--no-tablespaces','--set-gtid-purged=OFF','--hex-blob',db],
  {encoding:'utf8',maxBuffer:32*1024*1024});
assert.equal(dump.status,0,dump.stderr);
sql('CREATE DATABASE '+restored+' CHARACTER SET utf8mb4');
try {
  sql('USE '+restored+';\n'+dump.stdout);
  const tables=sql('SHOW TABLES FROM '+db).split(/\r?\n/);
  assert.equal(sql('SHOW TABLES FROM '+restored),sql('SHOW TABLES FROM '+db));
  for(const name of tables){
    assert.match(name,/^[a-zA-Z0-9_]+$/);
    const rows=base=>sql('SELECT COUNT(*) FROM '+base+'.'+name);
    assert.equal(rows(restored),rows(db),name);
  }
  console.log('Respaldo y restauración OK',tables.length,'tablas');
} finally {
  sql('DROP DATABASE '+restored);
}}finally{if(app&&app.exitCode===null){app.kill();await new Promise(ok=>app.once('exit',ok))}sql('DROP DATABASE IF EXISTS '+db)}})().catch(e=>{console.error(e);process.exitCode=1})
