# Horizontal Scaling (Scale Out)
Existing server ko powerful banane ke bajaye additional application instances add kar do.

![image](images/img.png)


Isko Horizontal Scaling kehte hain.
- Instance 1, 2, 3 independently requests process karte hain.
- Load Balancer traffic distribute karta hai.
- Agar ek instance fail ho jaye, toh baaki instances requests process kar sakte hain.
- Application ideally stateless honi chahiye.
  Part 2: Dono mein actual difference
  Parameter	Vertical Scaling	Horizontal Scaling
  Approach	Existing server upgrade	More servers/instances add
  Architecture	Usually simpler	Load Balancer required
  Capacity	Hardware limit tak	Multiple machines add kar sakte hain
  Failure impact	Single server failure affects app	Other instances can continue
  Cost	Powerful machine expensive ho sakti hai	Multiple smaller machines
  Complexity	Relatively low	Higher
  Scaling limit	Hardware limit	Infrastructure and architecture limits

Ek important misconception
Horizontal scaling ka matlab ye nahi ki 3 instances hone se application automatically 3 times faster ho jayegi.

Example:
- 1 instance = 100 RPS handle karta hai.
- 3 instances = theoretical capacity 300 RPS ho sakti hai.
- Lekin agar PostgreSQL sirf 150 RPS handle kar sakta hai, toh database bottleneck ban jayega.
  Yahi humne Concept 2 mein HikariCP connection pool ke example mein dekha tha.

Horizontal scaling application layer ki capacity badhata hai, lekin database, network aur other shared dependencies ki capacity automatically nahi badhata.
Part 3: Real-world Java Spring Boot example
Suppose MiniShop mein ye configuration hai:

Initial setup:
Spring Boot Instance
CPU: 2 cores
RAM: 4 GB
Port: 8080


Traffic increase hone par do options hain.

Option A – Vertical Scaling

Server resources upgrade karo:
Spring Boot Instance
CPU: 8 cores
RAM: 16 GB
Port: 8080


Application code ya Load Balancer architecture mein necessarily change nahi karna padega.

Option B – Horizontal Scaling

Additional instances start karo:
Nginx Load Balancer
|
  -----------------
|       |       |
v       v       v
8081    8082    8083
|       |       |
  -----------------
       |
    PostgreSQL


Har instance same application code run karega, lekin different port/container par.
Part 4: Production mein important challenges
Horizontal scaling karte waqt kuch problems solve karni padti hain:
1. Session management: Agar user Instance 1 par login hua aur next request Instance 2 par gayi, toh local HTTP session available nahi hoga. Stateless JWT ya Redis-backed sessions use kar sakte hain.
2. Database connections: Har additional instance apna HikariCP pool bana sakta hai. Total connections database capacity cross kar sakte hain.
3. File storage: Instance 1 par upload ki file Instance 2 par automatically available nahi hogi. Shared object storage jaise S3 use kar sakte hain.
4. Scheduled jobs: Multiple instances same scheduled job execute kar sakte hain. Distributed locking ya job coordination ki zarurat ho sakti hai.
5. Configuration: Sabhi instances par consistent application configuration aur secrets maintain karne honge.

## Senior Developer ko kya dhyan rakhna chahiye?
Jab bhi horizontal scaling karte hain, HikariCP ka global connection budget calculate karna zaroori hai.

![image](images/img_1.png)

## Repository timing aur SQL execution timing mein difference
Maan lo:
Measurement	Time
API total latency (k6)	5000 ms
Repository call	4500 ms
SQL execution (EXPLAIN ANALYZE)	100 ms

Toh 4400 ms ka difference investigate karna padega.

Possible reasons:
1. HikariCP se connection acquire karne mein delay.
2. JDBC ke through database se result fetch karne mein delay.
3. Hibernate ORM mapping mein time.
4. Network latency.
5. Application mein additional processing.
   Dhyan rahe: EXPLAIN ANALYZE ka 100 ms manually run ki gayi query ka time hai. Ye guarantee nahi ki application mein bhi exactly 100 ms hi lagega.

## Question: Tum Senior Java Developer ho. Tumhe production incident investigate karna hai.
1. Tumhare according bottleneck kahan ho sakta hai?
2. Kya instances 3 se 6 karna chahiye? Kyun?
3. Kaun se 5 metrics ya components investigate karoge?
4. Database CPU sirf 35% hone ka kya significance hai?

### 1. Bottleneck kahan ho sakta hai?
   Correct
   Tumne kaha application instance mein bottleneck ho sakta hai, kyunki:
- Application CPU = 95%
- Database CPU = 35%
- HikariCP active = 8/20 per instance
- API latency = 2 seconds
  Ye indicators suggest karte hain ki application layer CPU-bound ho sakti hai.

Lekin abhi exact cause confirm nahi hua hai.

Possible causes:
- CPU-intensive business logic.
- Excessive object creation.
- Frequent garbage collection.
- JSON serialization/deserialization.
- Thread contention or synchronization.
- Inefficient loops or algorithms.
  Important: HikariCP active 8/20 hone ka matlab pool exhausted nahi hai. Lekin pending connection requests bhi check karna zaroori hai.
2. Kya instances 3 se 6 karne chahiye?
   Correct, with conditions
   Tumhara answer correct hai, kyunki application CPU 95% hai.

Agar application CPU-bound hai aur application stateless hai, toh horizontal scaling useful ho sakti hai.

Example:

![image](images/img_2.png)

Lekin scaling se pehle verify karenge:
1. Load balancer traffic properly distribute kar raha hai?
2. Application instances stateless hain?
3. Database aur downstream services additional load handle kar sakte hain?
4. CPU utilization genuinely request processing ke karan high hai?
3. Kaun se 5 metrics investigate karoge?
   Tumne CPU, connection pool, global budget aur latency identify kiye. Direction sahi hai, lekin interview mein exact metrics batane chahiye.

Main ye 5 investigate karunga:
No.	Metric / Component	Kya identify karna hai?
1	Application CPU per instance	Kya sab instances CPU-bound hain?
2	JVM GC metrics	Excessive garbage collection toh nahi?
3	Thread pool / Tomcat threads	Requests threads ke liye wait toh nahi kar rahi?
4	HikariCP metrics	Active, idle, pending, acquisition time
5	API latency breakdown	Kis endpoint ya processing stage mein time lag raha hai?

Saath mein PostgreSQL CPU, slow queries aur Nginx upstream distribution bhi check karunga.
4. Database CPU 35% hone ka significance?
   Correct
   Tumne kaha database par comparatively kam load hai aur application request handling mein problem ho sakti hai.

Bilkul.

Lekin ek important distinction:

Database CPU 35% ka matlab database completely free nahi hai.

Database mein phir bhi:
- Slow queries ho sakti hain.
- Locks ho sakte hain.
- Disk I/O bottleneck ho sakta hai.
- Network delays ho sakte hain.
  Bas available evidence ke according database CPU saturation primary suspect nahi hai.

5. Interview mein tumhara complete answer
   Is answer ko practice karna:

"I suspect that the application layer is the primary bottleneck because application CPU utilization is 95%, while database CPU utilization is only 35%. HikariCP active connections are 8 out of 20 per instance, so there is no immediate indication of connection pool exhaustion.

I would investigate JVM garbage collection, thread pool utilization, endpoint-level latency, CPU profiling, and load balancer distribution.

If the application is confirmed to be CPU-bound and stateless, I would consider scaling from three to six instances while monitoring database and downstream dependencies. I would also verify whether the scaling actually reduces latency and error rates."
