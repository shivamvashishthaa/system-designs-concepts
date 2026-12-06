Nginx Load Balancer Setup
3.1 Nginx configuration file create karo
Project root directory mein nginx naam ka folder banao:
mkdir -p nginx


Is folder ke andar nginx.conf file create karo.

Project structure:
minishop/
├── nginx/
│   └── nginx.conf
├── src/
├── pom.xml
└── docker-compose.yml


3.2 nginx.conf

events {
    worker_connections 1024;
}

http {

    upstream minishop_backend {

        server host.docker.internal:8081;
        server host.docker.internal:8082;

    }

    server {

        listen 80;

        location / {

            proxy_pass http://minishop_backend;

            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For
                $proxy_add_x_forwarded_for;

        }
    }
}



Important concepts:
- upstream: Backend servers ka group define karta hai.
- server: Backend Spring Boot instances define karta hai.
- listen 80: Nginx port 80 par requests receive karega.
- proxy_pass: Request ko selected backend instance tak forward karega.
- Default Nginx upstream algorithm: Round Robin.
3.3 Docker Compose mein Nginx service add karo
Apne existing docker-compose.yml mein PostgreSQL service ko delete mat karna. Sirf ye service add karo:
services:

  nginx-lb:
    image: nginx:alpine
    container_name: minishop-nginx-lb

    ports:
      - "80:80"

    volumes:
      - ./nginx/nginx.conf:/etc/nginx/nginx.conf:ro

    extra_hosts:
      - "host.docker.internal:host-gateway"

    restart: unless-stopped


Linux par host-gateway Docker container ko host machine ke Spring Boot instances tak pahunchne deta hai.
3.4 Nginx start karo
Project root directory mein:
docker compose up -d nginx-lb


Check:
docker ps


Nginx container running hona chahiye.
3.5 Load Balancing test karo
Terminal mein ye command execute karo:
for i in {1..10}; do
  curl -s http://localhost/api/v1/instance
  echo
done


Expected behaviour
Requests approximately alternate hongi:
instance-1
instance-2
instance-1
instance-2
instance-1
instance-2
...


Exact order ya distribution retries aur failures ki wajah se change ho sakta hai.

Learning checkpoint
Is experiment se tum verify karoge ki client ko backend ka port pata hone ki zaroorat nahi hai. Client sirf Nginx ko request bhejta hai, aur Nginx backend select karta hai.

Abhi ye 3 cheezein complete karo:
1. nginx.conf create karo.
2. Docker Compose se Nginx start karo.
3. 10 requests bhejkar output check karo.

Important: Ek production-level concept
Abhi humne Nginx mein basic upstream configuration use ki hai. Open-source Nginx active health checks automatically perform nahi karta.

Passive failure detection ke liye upstream configuration mein max_fails aur fail_timeout use kiye ja sakte hain. Lekin failed instance ko unavailable mark karne se pehle kuch requests fail ho sakti hain.

Isliye experiment ka result observe karna important hai.

## Passive vs Active Health Check
Passive Health Check
Load Balancer actual requests ke results observe karta hai.

Example:
1. Nginx Instance 2 ko request bhejta hai.
2. Instance 2 connection refused ya timeout return karta hai.
3. Nginx failure count observe karta hai.
4. Configured max_fails aur fail_timeout ke according backend temporarily unavailable mark ho sakta hai.
   Active Health Check
   Load Balancer independently periodic health requests bhejta hai.

Example:
Every 5 seconds
|
v
GET /actuator/health
|
v
Is response UP?
/       \
Yes       No
|         |
Healthy   Unhealthy


Spring Boot Actuator mein health endpoint humare paas already hai.
Feature	Passive	Active
Actual traffic observe	Yes	Not required
Independent health probe	No	Yes
Failure detection	Request ke baad	Periodically
Example	Nginx OSS upstream	Nginx Plus

3. Production scenario
   Suppose ShopSphere mein 3 Product Service instances hain:
- Instance 1: healthy
- Instance 2: crashed
- Instance 3: healthy
  Agar Load Balancer Instance 2 ko unavailable mark kar deta hai, toh new requests Instance 1 aur 3 ko route hongi.

Lekin agar PostgreSQL down hai, toh teeno instances fail ho sakti hain. Sirf Load Balancer lagane se database problem solve nahi hogi.

## Production Failure Scenarios
Scenario 1: Backend Instance Suddenly Crashed
Critical failure
Production situation:

ShopSphere Product Service ke 3 instances running hain:
- Instance 1 – Healthy
- Instance 2 – Crashed
- Instance 3 – Healthy
  Client continuously requests bhej raha hai.
  Client

![request](images/img.png)



Problem:
Load Balancer agar crashed instance ko requests bhejta rahega, toh clients ko 502/503 errors mil sakte hain.

Solution:
1. Health check ya passive failure detection se instance failure identify karo.
2. Unhealthy instance ko backend pool se temporarily remove karo.
3. Remaining healthy instances par traffic distribute karo.
4. Crashed instance restart hone ke baad health verify karo.
5. Healthy hone par pool mein wapas add karo.
   Interview answer:

"When a backend instance crashes, the load balancer should stop routing new requests to that instance after detecting its failure. It should distribute traffic among healthy instances and allow the failed instance to rejoin only after recovery and health verification."

Scenario 2: All Instances Healthy, But Application Is Slow
Performance degradation
Production situation:

Tumhare paas 3 Spring Boot instances hain. Teeno UP hain, lekin API response 200 ms se 5 seconds ho gaya.

Possible root causes:
- PostgreSQL query slow.
- Database connection pool exhausted.
- JVM Garbage Collection overhead.
- CPU utilization high.
- External API slow.
- Thread pool exhausted.
  Important: Healthy instance ka matlab ye nahi ki application fast bhi hai.
  Example: HikariCP connection pool exhaustion
  Suppose:
  Metric	Value
  Instance count	3
  Maximum pool size per instance	20
  Total potential connections	60
  PostgreSQL available capacity	50

Agar sabhi instances apne pools fill kar dein, toh database connection capacity exceed ho sakti hai.

Solution:
- HikariCP active, idle aur pending connections monitor karo.
- Slow SQL queries identify karo.
- Query execution plans analyse karo.
- Database connection capacity calculate karo.
- Pool size workload aur DB capacity ke according tune karo.
  Senior-level learning: More application instances add karne se database par connection pressure aur badh sakta hai.

Scenario 3: One Instance Is Much Slower Than Others
Production situation:

3 instances hain:
Instance	Average response time
Instance 1	50 ms
Instance 2	60 ms
Instance 3	2,000 ms

Round Robin sabhi instances ko approximately equal requests deta hai.

Problem: Instance 3 slow hone ke bawajood traffic receive karta rahega.

Possible reasons:
- Instance 3 ka CPU overloaded.
- JVM GC pauses.
- Slow downstream connection.
- Network issue.
- Resource contention.
  Solution:
- Instance-wise latency monitor karo.
- Slow instance ki RCA karo.
- Appropriate health/readiness checks lagao.
- Zaroorat par instance ko temporarily traffic se remove karo.
- Least Response Time jaise suitable algorithm par consider karo, agar LB support karta ho.
  Yaad rakho: Round Robin automatically CPU-aware ya latency-aware nahi hota.

Scenario 4: Load Balancer Itself Crashes
Single Point of Failure
Production situation:

Tumhare paas 5 healthy Spring Boot instances hain, lekin sirf ek Nginx Load Balancer hai.

Agar Nginx crash ho gaya, toh client backend tak pahunch hi nahi paayega.

![request](images/img_1.png)


Solution: High Availability

Multiple Load Balancer instances deploy karo.
- Active-Passive architecture.
- Active-Active architecture.
- Cloud-managed Load Balancer.
- Virtual IP / DNS-based failover, architecture ke according.
  Interview point: Load Balancer bhi highly available hona chahiye; warna woh khud single point of failure ban sakta hai.

Scenario 5: Traffic Suddenly Increases (Traffic Spike)
Traffic surge
Production situation:

ShopSphere par normal traffic 500 RPS hai. Sale ke time traffic 5,000 RPS ho gaya.

Consequences:
- CPU utilization increases.
- Request queue grows.
- Response latency increases.
- Thread pools exhaust ho sakte hain.
- Database overloaded ho sakta hai.
- 5xx errors increase ho sakte hain.
  Solution:
1. Multiple backend instances add karo.
2. Load Balancer se traffic distribute karo.
3. Auto Scaling implement karo.
4. Caching use karo.
5. Database bottlenecks optimise karo.
6. Rate Limiting aur Backpressure implement karo.
   Important: Load Balancing aur Auto Scaling alag concepts hain.
- Load Balancing: Existing instances mein traffic distribute karta hai.
- Auto Scaling: Demand ke according instances add/remove karta hai.

Scenario 6: Sticky Session Creates Uneven Load
Production situation:

Maan lo 100 users hain, lekin 70 users accidentally Instance 1 par stick ho gaye.
Instance	Users
Instance 1	70
Instance 2	15
Instance 3	15

Ab Instance 1 overloaded ho sakta hai, jabki baaki instances relatively idle hain.

Solution:

Prefer stateless Spring Boot applications.
- Session data Redis mein store karo.
- JWT-based authentication use karo.
- Application instance ke local memory par session dependency avoid karo.
  Tumhare MiniShop architecture mein stateless APIs aur shared database isi direction mein help karte hain.

Production Monitoring – Kya monitor karna chahiye?
Load Balancing implement karna enough nahi hai. Humein pata hona chahiye ki production mein kya ho raha hai.
Metric	Kya batata hai?
Requests per instance	Traffic distribution
Instance CPU	CPU overload
JVM Heap	Memory pressure
GC Pause	Garbage Collection impact
p95/p99 latency	Slow requests
HTTP 5xx rate	Server-side errors
Active DB connections	Connection pool usage
Pending requests	Queue/thread pressure
Health status	Instance availability

Recommended monitoring stack for MiniShop:
- Micrometer – Metrics instrumentation.
- Prometheus – Metrics collection.
- Grafana – Dashboards.
- OpenTelemetry – Distributed tracing.

## 1. Production troubleshooting ka correct sequence
Maan lo ShopSphere mein users report kar rahe hain:
- Product API slow hai.
- Kabhi-kabhi 502 Bad Gateway aa raha hai.
- Teeno Spring Boot instances UP hain.
  Hum investigation is order mein karenge:

![ss](images/img_2.png)

## Ab har step detail mein samjho
Step 1 – Load Balancer kaise check karenge?
Nginx ek request ko backend Spring Boot instance tak forward karta hai.

Maan lo:
Instance	Response
Instance 1	50 ms
Instance 2	60 ms
Instance 3	5,000 ms

Humein pata karna hai ki Nginx:
- Requests properly distribute kar raha hai ya nahi.
- Kisi unavailable instance ko request bhej raha hai ya nahi.
- Backend se timeout aa raha hai ya nahi.
- Upstream connection failures aa rahe hain ya nahi.
  Nginx logs:
  docker compose logs --tail=100 nginx-lb


Important errors:
Error	Meaning
Connection refused	Backend port par connection accept nahi hua
Upstream timed out	Backend ne time par response nahi diya
502 Bad Gateway	Nginx ko valid upstream response nahi mila
504 Gateway Timeout	Upstream response ka wait timeout ho gaya

Senior-level point: 502 dekhkar directly Nginx ko faulty nahi bolenge. Nginx sirf upstream problem report kar raha ho sakta hai.
Step 2 – Spring Boot instances kaise investigate karenge?
Ab check karenge ki teeno instances ke andar kya chal raha hai.

Important metrics:
Metric	Kya investigate karna hai?
CPU Usage	Kya CPU 90–100% hai?
JVM Heap	Kya memory pressure hai?
GC Pause	Kya Garbage Collection requests delay kar rahi hai?
Thread Pool	Kya application threads busy hain?
API Latency	Kaunsi API slow hai?

Example:
 
![sdf](images/img_3.png)

Instance 3 ka CPU 95% hai. Ho sakta hai:
- Koi expensive calculation chal rahi ho.
- Excessive threads create ho rahe hon.
- GC overhead high ho.
- Koi specific API bahut CPU consume kar rahi ho.
  Is case mein instance-wise logs, thread dumps aur profiling se investigate karenge.
  Step 3 – Database Connection Pool Exhaustion
  Ye Java Spring Boot developers ke liye bahut important hai.

MiniShop mein hum HikariCP use kar rahe hain, jo JDBC connections manage karta hai.

![sdfd](images/img_4.png)

Example:
- Maximum pool size = 20
- Active connections = 20
- Idle connections = 0
- Pending threads = 15
  Iska matlab available connections nahi hain aur 15 threads connection ka wait kar rahe hain.

Spring Boot application alive hai, lekin DB-dependent APIs slow ya timeout ho sakti hain.

Kaise investigate karenge?

Spring Boot Actuator/Micrometer metrics mein ye metrics dekhenge:
Metric	Meaning
hikaricp.connections.active	Currently used connections
hikaricp.connections.idle	Available idle connections
hikaricp.connections.pending	Connection ka wait karne wale threads
hikaricp.connections.max	Maximum configured connections

Example:
Active connections : 20
Idle connections   : 0
Pending threads    : 15
Maximum pool size  : 20


Possible connection pool exhaustion
Possible fixes:
1. Slow SQL queries optimise karo.
2. Transactions unnecessarily long mat rakho.
3. Connections properly close/release ho rahe hain, verify karo.
4. Connection leaks investigate karo.
5. Pool size ko database capacity ke according tune karo.
   Sirf pool size 20 se 100 kar dena solution nahi hai. Isse PostgreSQL overload ho sakta hai.
   Step 4 – Production traffic stable kaise rakhenge?
   Maan lo investigation chal rahi hai aur Instance 3 bahut slow hai.

Temporary mitigation:
- Instance 3 ko traffic se remove karo, agar woh genuinely unhealthy hai.
- Healthy instances par traffic distribute karo.
- Traffic spike ho toh capacity ke according scaling karo.
- Unnecessary requests par rate limiting apply karo.
- Cache use karke repeated database reads reduce karo.
  Lekin ye sab root cause fix karne ka replacement nahi hain.
  Step 5 – Permanent fix kaise implement karenge?
  Suppose RCA se pata chala ki Product API ki SQL query slow thi aur connection pool exhaust ho raha tha.

Permanent actions:
1. Slow query identify karo.
2. EXPLAIN ANALYZE se execution plan inspect karo.
3. Appropriate database index add karo, agar query pattern justify karta hai.
4. Unnecessary database calls reduce karo.
5. Connection pool tune karo.
6. Load testing karke verify karo.
7. Monitoring alerts configure karo.

4. Interview mein iska complete answer kaise dena hai?
   Is answer ko samjho. Ratta mat maarna.
   Senior Java Backend Interview Answer
   Reference answer

"First, I would not assume that the application is completely healthy just because all three Spring Boot instances are UP.

I would investigate the issue layer by layer.

First, I would check the Nginx Load Balancer logs to identify upstream connection failures, timeouts, 502 responses and traffic distribution across instances.

Second, I would investigate the Spring Boot instances by checking CPU utilization, JVM heap, garbage collection pauses, thread pool usage and instance-wise API latency.

Third, I would investigate PostgreSQL and HikariCP metrics, especially active connections, idle connections, pending threads and slow SQL queries.

If the database connection pool is exhausted, I would investigate long-running queries, connection leaks and transaction duration rather than blindly increasing the pool size.

For immediate mitigation, I would remove a genuinely unhealthy instance from traffic and distribute requests across healthy instances, while controlling excessive traffic if required.

Finally, I would perform root cause analysis, optimise the bottleneck, run load tests and configure monitoring and alerts to prevent recurrence."

Ye ek systematic production troubleshooting answer hai.

## HikariCP exhaustion kaise hota hai?
Spring Boot mein jab repository database query execute karti hai, toh application ko connection chahiye.

Example:
productRepository.findAll();


Simplified internal flow:

![sdfds](images/img_5.png)

Ab 21st request aati hai:
- HikariCP free connection search karega.
- Koi free connection nahi mila.
- Request wait karegi.
- Pending threads increase honge.
- Connection timeout hua toh request fail ho sakti hai.
  Example configuration:
  spring:
  datasource:
  hikari:
  maximum-pool-size: 20
  connection-timeout: 30000


Yahan connection-timeout: 30000 ka matlab maximum approximately 30 seconds wait.

Iska matlab API 30 seconds tak wait kar sakti hai, agar application ke doosre timeouts pehle trigger na hon.
3. Actual production troubleshooting kaise karenge?
   Ab maan lo tumhe production incident assign hua hai. Tum Java developer ho aur tumhe root cause find karna hai.
   Step A – HikariCP metrics check karo
   MiniShop ke application.yml mein temporarily metrics exposure configure karo:
   management:
   endpoints:
   web:
   exposure:
   include: health,info,metrics


Application restart karne ke baad ye endpoints check karo:
curl http://localhost:8081/actuator/metrics/hikaricp.connections.active


curl http://localhost:8081/actuator/metrics/hikaricp.connections.idle


curl http://localhost:8081/actuator/metrics/hikaricp.connections.pending


curl http://localhost:8081/actuator/metrics/hikaricp.connections.max


Ye metrics tumhe batayengi ki connections used hain, free hain ya requests wait kar rahi hain.

Note: Production mein metrics endpoints ko publicly expose nahi karna chahiye. Authentication aur restricted access rakho.
Step B – PostgreSQL mein active queries check karo
PostgreSQL mein ye query execute karenge:
SELECT
pid,
usename,
state,
wait_event_type,
wait_event,
query_start,
now() - query_start AS duration,
query
FROM pg_stat_activity
WHERE datname = 'minishop_db'
ORDER BY query_start ASC;


Isse pata chalega:
- Kaunse database sessions active hain.
- Kaunsi query execute ho rahi hai.
- Query kitni der se chal rahi hai.
- Koi session wait kar raha hai ya nahi.
  Specially idle in transaction sessions bhi investigate karne chahiye. Ye transactions open chhod sakte hain aur resources hold kar sakte hain.
  Step C – Connection leak detect karo
  HikariCP configuration mein diagnostic setting add kar sakte ho:
  spring:
  datasource:
  hikari:
  leak-detection-threshold: 20000


Agar connection 20 seconds se zyada checked-out rahta hai, HikariCP warning log kar sakta hai.

Important: Har long-running connection leak nahi hota. Long-running legitimate query bhi warning trigger kar sakti hai. Logs ko investigate karna zaroori hai.
Step D – Permanent fix
Root cause ke according:
Root cause	Possible fix
Slow SQL	Query optimisation, appropriate indexes
Long transaction	Transaction boundary reduce karna
Connection leak	Connection lifecycle fix karna
High concurrency	Workload control, capacity planning
DB overload	Database optimisation and scaling

Ek important baat: Agar 3 instances hain aur har instance ka pool size 20 hai, toh maximum potential connections 60 ho sakte hain. PostgreSQL capacity ke saath is total ko plan karna hoga.

4. Tumne ab kya seekha?
   Tum ab ye distinction samajh sakte ho:
   Component	Responsibility
   Nginx	Requests ko backend instances tak route karna
   Spring Boot	Business logic execute karna
   HikariCP	JDBC connections manage karna
   PostgreSQL	Data store aur queries execute karna

Aur sabse important:

Application UP ≠ Application healthy ≠ Application performant.

Ye distinction interviews mein bahut kaam aayega.
5. Concept 2 – Final interview evaluation
   Tumhara current understanding:
- Load Balancing fundamentals: Clear
- Round Robin practical implementation: Successful
- Multiple Spring Boot instances: Successful
- Failure handling: Basic experiment successful
- Production scenarios: Correct 5/5
- Database connection pool troubleshooting: Correct root-cause direction
