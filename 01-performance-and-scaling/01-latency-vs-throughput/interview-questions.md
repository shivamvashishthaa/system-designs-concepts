# Scenario based questions

## Real-world ShopSphere scenario

### 1. Maan lo ShopSphere par ek sale chal rahi hai.

Normal traffic:

![normal-traffic](01-performance-and-scaling/01-latency-vs-throughput/diagrams/img_4.png)

Ab customer ko product details load hone mein 5 seconds lag rahe hain.

Tum Java Backend Engineer ho aur tumhe issue investigate karna hai.

Possible root causes:

- Database connection pool exhausted.
- Slow SQL queries.
- Redis cache miss.
- Thread pool exhausted.
- Downstream service slow.
- CPU utilization high.

Production mein tumhara kaam sirf server restart karna nahi hai.  
Tumhe root cause identify karna hai.  
Troubleshooting kaise karoge?

| Step | Kya check karoge?          |
|------|----------------------------|
| 1    | API latency metrics        |
| 2    | CPU and memory utilization |
| 3    | Thread pool utilization    |
| 4    | HikariCP connection pool   |
| 5    | Slow SQL queries           |
| 6    | Redis hit/miss ratio       |
| 7    | Distributed traces         |

Is tarah Latency vs Throughput ka concept production troubleshooting mein use hota hai.

## Interview mein pooche jaane wale important questions

| **Question**                                              | **Expected understanding**         |
|-----------------------------------------------------------|------------------------------------|
| Latency vs Throughput?                                    | 	Difference and units               |
| Kya high throughput always better hai?                    | 	 Workload aur latency requirements |
| Latency suddenly increase ho toh?                         | 	Root cause investigation           |
| Throughput kaise improve karoge?                          | 	Caching, DB optimization, scaling  |
| 1000 RPS ka matlab?                                       | 	Per-second completed requests      |
| Kya latency increase se throughput decrease ho sakta hai? | 	Queueing and resource saturation   |
| Average latency enough hai?                               | 	Percentiles, p95, p99              |

## Maan lo tumhare ShopSphere Product Service par Black Friday sale ke time ye metrics observe hue:

| Metric           | Normal  | Sale ke time |
|------------------|---------|--------------|
| Incoming traffic | 500 RPS | 	5000 RPS     |
| Average latency  | 200 ms  | 	5000 ms      |
| CPU utilization  | 35%     | 	90%          |
| Error rate       | 0.1%    | 	 8%          |

Tum Senior Java Backend Engineer ho.

Interviewer tumse poochta hai:

1. Is situation mein exactly kya problem ho rahi hai?
2. Latency aur throughput ke perspective se is problem ko kaise explain karoge?
3. Sabse pehle kaunse 5 metrics ya components investigate karoge?
4. Is problem ko solve karne ke liye kya approach follow karoge?
5. Kya sirf horizontal scaling karna sufficient hoga? Kyun?


## Interview concepts
In questions ke answers prepare karo:
1. Pagination kya hai aur large datasets mein kyu zaroori hai?
2. Page aur Slice mein kya difference hai?
3. OFFSET pagination ka drawback kya hai?
4. Keyset pagination kaise improve karti hai?
5. LIMIT aur OFFSET database mein kaise work karte hain?
6. Pageable internally sorting kaise handle karta hai?
7. Pagination ke saath total count query expensive kyu ho sakti hai?
   Ek important production scenario:

Suppose database mein 10 million products hain aur client request karta hai:
GET /api/v1/products?page=100000&size=100


Tum kaise investigate karoge ki request slow kyu ho rahi hai? OFFSET, index, query plan aur cursor pagination ke perspective se explain karna.


## Interview practice
Ye 3 questions tumhare practical test se directly connected hain:
1. Agar 1 VU se 10 VU karne par RPS increase hua, lekin p95 latency bhi increase hui, to iska kya meaning hai?
2. Agar incoming traffic 500 RPS hai lekin completed throughput 300 RPS hai, to kya ho raha ho sakta hai?
3. Agar CPU 90% hai aur p99 latency suddenly increase ho rahi hai, to tum kaunse components investigate karoge?


## Scenario:

ShopSphere ke Product Service par traffic badh raha hai. Throughput increase ho raha hai, lekin p95 latency bhi increase ho rahi hai.

Interview mein English mein explain karo:
1. Throughput aur p95 latency dono ek saath kyu increase ho sakte hain?
2. Kya iska matlab system better perform kar raha hai?
3. Kaun se 5 metrics investigate karoge?
4. Database bottleneck aur application bottleneck mein difference kaise identify karoge?
5. Kya sirf horizontal scaling se problem solve ho jayegi?
   Tumhara answer milne par main locked 10-point interview rubric se evaluate karunga.