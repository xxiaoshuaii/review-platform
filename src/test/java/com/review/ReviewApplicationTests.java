package com.review;

import com.review.entity.Shop;
import com.review.service.IShopService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@SpringBootTest
class ReviewApplicationTests {

    @Resource
    private IShopService shopService;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Test
    void testsaveShop(){
        // 获取所有店铺信息
        List<Shop> list = shopService.list();
        Map<Long,List<Shop>> map = list.stream().collect(
                Collectors.groupingBy(Shop::getTypeId)
        );
        for(Map.Entry<Long,List<Shop>> entry : map.entrySet()){
        String key = "shop:id:" + entry.getKey();
        List<Shop> shop = entry.getValue();
        List<RedisGeoCommands.GeoLocation<String>> locations = new ArrayList<>(shop.size());
        for(Shop s : shop) {
             locations.add(new RedisGeoCommands.GeoLocation<>(
                    s.getId().toString(),
                    new Point(s.getX(),s.getY())
            ));
        }
            stringRedisTemplate.opsForGeo().add(key,locations);
        }
    }


    @Test
    void UV() {
        String key = "UV";
        String[] num = new String[1000];
        int j = 0;
        for (int i = 0; i < 1000000; i++) {
        j =  i % 1000;
        num[j] = key + i;
        if (j == 999) {
            stringRedisTemplate.opsForHyperLogLog().add("LL", num);
        }
        }
        Long count = stringRedisTemplate.opsForHyperLogLog().size("LL");
        System.out.println("count = " + count);
    }
}
