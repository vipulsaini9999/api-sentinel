package com.sentinel;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/api")
public class Monitor {
 private final JdbcTemplate db; private final ObjectProvider<JavaMailSender> mail;
 private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
 @Value("${MONITOR_HOSTS:}") String hosts;
 @Value("${ALERT_TO:}") String recipient;
 Monitor(JdbcTemplate db,ObjectProvider<JavaMailSender> mail){this.db=db;this.mail=mail;}
 record Project(String name){}
 record Endpoint(String name,String environment,String url){}
 @GetMapping("/projects") public Object projects(){return db.queryForList("select * from project order by name");}
 @PostMapping("/projects") public void add(@RequestBody Project p){db.update("insert into project(name) values (?)",p.name());}
 private URI validate(String url){URI u=URI.create(url);if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||Arrays.stream(hosts.split(",")).map(String::trim).noneMatch(h->h.equalsIgnoreCase(u.getHost())))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Host not permitted");return u;}
 @GetMapping("/projects/{id}/endpoints") public Object endpoints(@PathVariable long id){return db.queryForList("select * from endpoint where project_id=? order by id",id);}
 @PostMapping("/projects/{id}/endpoints") public void addEndpoint(@PathVariable long id,@RequestBody Endpoint e){validate(e.url());db.update("insert into endpoint(project_id,name,environment,url) values (?,?,?,?)",id,e.name(),e.environment(),e.url());}
 @GetMapping("/projects/{id}/history") public Object history(@PathVariable long id){return db.queryForList("select h.*,e.name from check_history h join endpoint e on e.id=h.endpoint_id where e.project_id=? order by h.checked_at desc limit 200",id);}
 @PostMapping("/projects/{id}/check") public synchronized void check(@PathVariable long id){for(var e:db.queryForList("select * from endpoint where project_id=?",id))probe(e);}
 @Scheduled(fixedDelay=60000) public synchronized void scheduled(){for(var e:db.queryForList("select * from endpoint"))probe(e);}
 private void probe(Map<String,Object> e){long start=System.nanoTime();String status="DOWN";try{var response=client.send(HttpRequest.newBuilder(validate(e.get("url").toString())).timeout(Duration.ofSeconds(10)).GET().build(),HttpResponse.BodyHandlers.discarding());if(response.statusCode()>=200&&response.statusCode()<300)status=(System.nanoTime()-start)/1000000>2000?"DEGRADED":"UP";}catch(InterruptedException ex){Thread.currentThread().interrupt();return;}catch(Exception ex){}
 long ms=(System.nanoTime()-start)/1000000;Object id=e.get("id");db.update("update endpoint set status=?,latency_ms=?,checked_at=now() where id=?",status,ms,id);db.update("insert into check_history(endpoint_id,status,latency_ms) values (?,?,?)",id,status,ms);
 String old=e.get("status").toString();if(!recipient.isBlank()&&!old.equals(status)&&(status.equals("DOWN")||old.equals("DOWN"))){try{var sender=mail.getIfAvailable();if(sender!=null){var msg=new SimpleMailMessage();msg.setTo(recipient);msg.setSubject("API Sentinel: "+status);msg.setText("Project "+e.get("project_id")+" / "+e.get("name")+": "+old+" -> "+status);sender.send(msg);}}catch(Exception ex){System.err.println("Alert delivery failed for endpoint "+id);}}
 }
}