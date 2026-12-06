# CDN
Part 1: CDN kya hota hai aur iski zaroorat kyun padti hai?
Sabse pehle ShopSphere ka ek scenario imagine karo.

Maan lo:
- ShopSphere par 10 lakh users hain.
- Ek user Product Listing page open karta hai.
- Page par 20 products hain.
- Har product ki image 500 KB ki hai.
- Images application server se serve ho rahi hain.
  Ab calculate karo:

![image](images/img.png)

Yaani ek user approximately 10 MB product images download kar raha hai.

Agar 10,000 users same time par page open karte hain:

![image](images/img_1.png)

Yaani approximately 100 GB image data transfer!

Socho agar saari images tumhare Spring Boot application server se serve hongi toh kya hoga?
- Application server ka network bandwidth consume hoga.
- Server par unnecessary load badhega.
- Users ko images load hone mein time lag sakta hai.
- Different countries ke users ko latency zyada mil sakti hai.
  Yahin CDN ka role aata hai.
### 1. CDN kya hota hai?
   CDN ka full form hai Content Delivery Network.

CDN geographically distributed servers ka network hota hai jo users ko content unke nearest available CDN location se deliver karta hai.

Ismein commonly ye content serve hota hai:
- Product images
- CSS files
- JavaScript files
- Videos
- Fonts
- Static HTML
- Downloadable files

![image](images/img_2.png)

### 2. CDN ke bina request flow

![image](images/img_3.png)

Har image request application infrastructure tak pahunch rahi hai.

Iska matlab application ko API processing ke alawa static content delivery ka workload bhi handle karna pad raha hai.

### 3. CDN ke saath request flow

![image](images/img_4.png)


Ab image request har baar Spring Boot application tak nahi jaati.

CDN edge server par image cached hai toh wahi se user ko mil jaati hai.
### 4. CDN ke do important terms
   A. Cache HIT

User ne image request ki aur CDN ke paas us image ki cached copy already available hai.

Result: CDN directly image deliver karega.

B. Cache MISS

User ne image request ki, lekin CDN edge par image available nahi hai.

Result:
1. CDN origin server se image request karega.
2. Origin image return karega.
3. CDN image cache kar sakta hai.
4. User ko image deliver hogi.
   Agli request par Cache HIT ho sakta hai.
5. ShopSphere mein CDN ka practical use
   Content	CDN use karna chahiye?
   Product images	Yes
   Product videos	Yes
   CSS / JavaScript	Yes
   Logo / icons	Yes
   Public downloadable invoices	Carefully, access control ke saath
   User private profile documents	Private delivery strategy required
   Payment API response	Normally no

Important: CDN ka matlab database replace karna nahi hai. CDN primarily content delivery aur caching ke liye hai.

## CDN Caching Internals
1. CDN content kitni der store karta hai? – TTL
   TTL ka full form hai Time To Live.

TTL define karta hai ki CDN kisi content ko kitni der cache mein store kar sakta hai.

Example: ShopSphere par product image upload hui.

![image](images/img_5.png)

TTL ke liye origin HTTP response mein Cache-Control header use kar sakta hai.
Cache-Control: public, max-age=3600


Iska matlab: content ko 3600 seconds (1 hour) tak cache kiya ja sakta hai.
2. Cache Key kya hoti hai?
   CDN decide kaise karta hai ki do requests same content maang rahi hain ya different?

Iske liye Cache Key use hoti hai.

Example:
GET /images/phone.jpg?size=small
GET /images/phone.jpg?size=large


Agar size parameter Cache Key ka part hai, toh CDN inhe different content samjhega.
- Small image → separate cache entry
- Large image → separate cache entry
  Agar Cache Key galat configure ho, toh wrong content serve ho sakta hai. Isliye query parameters, headers aur cookies ko carefully configure karna important hai.
3. Cache Invalidation – Content update hone par kya hoga?
   Suppose ShopSphere par product ki image change kar di.
- Old image CDN par cached hai.
- Origin par new image available hai.
- CDN abhi bhi old image serve kar sakta hai.
  Is problem ko solve karne ke liye do common approaches hain:

Approach A: CDN Purge

CDN ko command dete hain ki particular cached file remove karo.
Purge: /images/phone.jpg


Next request par CDN origin se latest image fetch karega.

Approach B: Versioned URL (Recommended for static assets)

Old URL:
/images/phone.jpg


New URL:
/images/phone-v2.jpg


Ya:
/images/phone.jpg?v=2


New URL ka matlab CDN ke liye new cache key. Isliye old cached content accidentally serve nahi hoga.
4. CDN kya cache karna chahiye?
   Content	CDN caching
   Product images	Yes
   CSS / JavaScript	Yes
   Public logos and icons	Yes
   Public videos	Yes
   User-specific account details	Carefully; generally private
   Payment API responses	Usually no
   Private invoices	Only with strict access control

Important: Private content ko galti se public cache karna data leak ka reason ban sakta hai. Authentication aur cache policy dono correctly configure hone chahiye.

## MiniShop Practical Implementation
Ab hum MiniShop mein CDN ka behavior practically simulate karenge.

Ek clarification: Local machine par hum actual globally distributed CDN create nahi karenge. Hum existing Nginx ko edge-cache simulator ki tarah configure karenge. Isse CDN ke core concepts practically samajh aayenge:
- Cache HIT / MISS
- TTL
- Origin request
- Cache response
- Content update and invalidation
1. Architecture

![image](images/img_6.png)

2. Implementation plan
   Step	Task
   1	MiniShop mein sample product images add karna
   2	Spring Boot se images serve karna
   3	Nginx mein proxy_cache configure karna
   4	Same image ko multiple times request karna
   5	Cache HIT/MISS observe karna
   6	TTL aur invalidation test karna

Nginx mein hum proxy_cache_path, proxy_cache_valid aur add_header jaise directives use karenge.

Example expected response:
X-Cache-Status: MISS


First request par MISS aa sakta hai.
X-Cache-Status: HIT


Same image dobara request karne par HIT aa sakta hai.


