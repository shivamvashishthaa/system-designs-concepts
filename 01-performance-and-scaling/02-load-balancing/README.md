# Load Balancing

## 1. Load Balancing kya hota hai?

Load Balancing ek technique hai jisme incoming client requests ko multiple application server instances ke beech
distribute kiya jata hai, taaki ek single server par excessive load na aaye.

Simple example:

Maan lo tumhara MiniShop Product API ek hi Spring Boot instance par chal raha hai.

![without-load-balance](images/img.png)

Ab hum 3 Spring Boot instances run karte hain aur unke aage Load Balancer lagate hain.

![with-load-balancer](images/img_1.png)

Ab requests multiple instances par distribute ho rahi hain.

Important: Load Balancer server ki processing speed automatically increase nahi karta. Ye available servers ke beech
traffic distribute karta hai.

## 2. Load Balancing ki zaroorat kyu padti hai?

Maan lo MiniShop par traffic badh gaya:

| Situation              | Without Load Balancer                      |
|------------------------|--------------------------------------------|
| Traffic increase       | Single instance overloaded                 |
| CPU utilization        | High                                       |
| Request queue          | Grow kar sakti hai                         |
| Response latency       | Increase ho sakti hai                      |
| Server crash           | Application unavailable                    |
| New instance add karna | Traffic automatically distribute nahi hoga |

### Load Balancing ke major benefits:

1. Scalability: Multiple instances ke through more traffic handle karna.
2. High Availability: Ek instance fail ho toh healthy instances requests handle kar sakti hain.
3. Fault Tolerance: Unhealthy instance ko traffic bhejna band karna.
4. Traffic Distribution: Requests ko different instances mein distribute karna.
5. Rolling Deployment: Deployment ke time instances ko gradually traffic se remove/add karna.

## 3. Load Balancer kaise work karta hai?

Typical request flow:
![request-flow](images/img_2.png)

## 4. Load Balancing algorithms

Ye interview ka bahut important topic hai.

| Algorithm                  | Working                                      |
|----------------------------|----------------------------------------------|
| Round Robin                | One by one requests distribute               |
| Weighted Round Robin       | Higher weight wale server ko more requests   |
| Least Connections          | Jis server par fewer active connections hain |
| Weighted Least Connections | Connections + server capacity                |
| IP Hash                    | Client IP ke basis par server selection      |
| Least Response Time        | Lower response-time server ko preference     |
| Random                     | 	Random server selection                      |

Example: Round Robin
Teen servers hain:

- Server A
- Server B
- Server C

Requests ka distribution:

![round-robin](images/img_3.png)

Round Robin simple hai, lekin ye server ki current capacity ya request processing time consider nahi karta.

Weighted Round Robin
Maan lo:

- Server A capacity = 5
- Server B capacity = 3
- Server C capacity = 2

  Total weight = 10.

Expected distribution:

- A = 50%
- B = 30%
- C = 20%

Is approach mein powerful server ko more traffic milta hai.

## 5. Layer 4 vs Layer 7 Load Balancing

Ye bhi interviews mein frequently poocha jata hai.

| Feature         | Layer 4                      | Layer 7                     |
|-----------------|------------------------------|-----------------------------|
| OSI Layer       | Transport                    | Application                 |
| Based on        | IP, TCP/UDP, port            | HTTP, URL, headers, cookies |
| Request content | Generally inspect nahi karta | Inspect kar sakta hai       |
| Example         | TCP Load Balancer            | HTTP Reverse Proxy          |
| Routing         | Network connection level     | Application request level   |

Example:

Layer 4:

- TCP connection ko Server A par forward kar diya.

Layer 7:

- `/products/**` → Product Service
- `/orders/**` → Order Service
- `/payments/**` → Payment Service

Senior-level point: Layer 7 load balancing application-level routing aur advanced policies support karta hai, lekin
  generally request inspect karne ka additional processing overhead hota hai.

## 6. MiniShop mein iska use

Abhi tumhara MiniShop Modular Monolith hai. Isliye initially ek Spring Boot application hai.

Future architecture:

![future-architecture](images/img_4.png)

Yahan teen instances same database ko access kar sakti hain.

Lekin production mein ek important concern hoga: database connection pool.

Agar har instance maximum 20 database connections allow karti hai, toh 3 instances theoretically 60 connections tak create kar sakti hain. PostgreSQL ki capacity ko accordingly configure karna hoga.
## 7. Abhi ke liye tumhara checkpoint
   Implementation shuru karne se pehle ye concepts samajhna zaroori hai:
- Load Balancer kya karta hai?
- Round Robin vs Weighted Round Robin
- Least Connections
- Layer 4 vs Layer 7
- Health checks
- Unhealthy instance removal
- Sticky sessions
- Reverse Proxy vs Load Balancer

## Ek important distinction yaad rakho:
- Round Robin: requests ko sequence mein distribute karta hai.
- Least Connections: active connections ke basis par server select karta hai.
- Least Response Time: response-time information ke basis par selection karta hai.
- Layer 7: HTTP path, headers aur host ke basis par routing kar sakta hai.

---

# Internal Working
## 1. Load Balancer server kaise select karta hai?
   Maan lo MiniShop ke paas 3 instances hain:
- Instance A: 8081
- Instance B: 8082
- Instance C: 8083  

Client requests Load Balancer par aati hain. Load Balancer ke paas backend servers ka ek pool hota hai.

![server-pool](images/img_5.png)

Load Balancer ko mainly 3 cheezein manage karni hoti hain:
1. Backend server list.
2. Server selection algorithm.
3. Server health status.

## 2. Health Check kya hota hai?
   Suppose Instance B crash ho gayi.

Agar Load Balancer ko pata hi nahi hai ki B down hai, toh woh B ko requests bhejta rahega.

Result:
- Kuch users ko 500 errors.
- Kuch requests timeout.
- Application availability reduce.
  
Is problem ko solve karta hai Health Check.

Spring Boot Actuator ka health endpoint:

```html
GET /actuator/health
```


Healthy response ka example:

```json
{
  "status": "UP"
}
```


Load Balancer periodically backend instance ko health request bhejta hai.

![Health-check](images/img_6.png)

Important: Health check ke do common types hain:
- Active health check: Load Balancer khud periodically probe request bhejta hai.
- Passive health check: Actual requests ke failures/timeouts observe karke server ko unhealthy mark kiya jata hai.
  Dono ka implementation Load Balancer par depend karta hai.
## 3. Nginx Load Balancer kya hai?
   Nginx ek popular web server aur reverse proxy hai, jo HTTP load balancing bhi kar sakta hai.

MiniShop mein iska flow:
```text

Client
|
v
Nginx :80
|
|---- Spring Boot :8081
|
|---- Spring Boot :8082
|
|---- Spring Boot :8083
        |
        v
        PostgreSQL
```


Nginx ke basic configuration ka example:
```text
http {
    upstream minishop_backend {
    server host.docker.internal:8081;
    server host.docker.internal:8082;
    server host.docker.internal:8083;
    }

    server {
        listen 80;

        location / {
            proxy_pass http://minishop_backend;

            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        }
    }
}
```

Default upstream distribution Round Robin hota hai.

Note: Ye conceptual example hai. Actual Docker deployment mein backend services ke container names aur Docker network use karenge, aur health-check configuration bhi separately add karenge.
## 4. Sticky Session kya hota hai?
   Maan lo user ki first request Instance A par gayi.

User ne login kiya aur application ne session data Instance A ki memory mein store kar diya.

Ab next request Instance B par chali gayi. B ke paas user ka session data nahi hai.

Result: User logout ho sakta hai ya session-related error aa sakta hai.

Is problem ko solve karne ka ek approach hai Sticky Session (Session Affinity).

![without Sticky session](images/img_7.png)

Sticky session mein same user ki requests ko generally same instance par route kiya jata hai.

Lekin Senior-level recommendation: Application ko stateless design karna better hai.
- Session state Redis mein store karo.
- Authentication ke liye JWT use kar sakte ho.
- Kisi specific instance ki in-memory session par dependency mat rakho.
  Isse kisi instance ke fail hone par bhi user doosri instance par continue kar sakta hai.
## 5. Reverse Proxy vs Load Balancer
   Dono related hain, lekin exactly same concept nahi hain.  


   Reverse Proxy	Load Balancer
   Client aur backend ke beech intermediary	Multiple backends mein traffic distribute karta hai
   Request forwarding	Server selection
   SSL termination kar sakta hai	Traffic distribution
   URL routing kar sakta hai	Health-based routing kar sakta hai

Nginx dono roles perform kar sakta hai.

Example:
```text

Client
|
v
Nginx Reverse Proxy
|
+---- /products --> Product instances
|
+---- /orders ----> Order instances

```

## 6. Production Failure Scenarios
Ye scenarios interviews mein kaafi important hain.  

### Scenario A: One instance crashes  
3 instances hain, B crash ho gayi.  
Expected behavior:
- Health check B ko unhealthy identify kare.
- New requests A aur C par route hon.
- B recover hone par health checks pass hone ke baad use pool mein wapas add kiya jaye.  

### Scenario B: All instances healthy, but database slow
- A, B, C sab requests receive kar rahi hain.
- PostgreSQL connection pool exhausted hai.
- Request latency badh rahi hai.  
  
Is situation mein sirf instances increase karna solution nahi hai. Additional instances database connections aur load aur badha sakti hain.

### Scenario C: One instance is much slower

Round Robin us slow instance ko bhi requests bhejta rahega, jab tak woh unhealthy declare na ho.  
Isliye server selection algorithm, health checks aur monitoring important hain.