package lab3;

import java.util.ArrayList;
import java.util.List;

record QueryResult(
        long total,
        List<Path> top10
) {
    public static QueryResult merge(QueryResult res1, QueryResult res2) {
        List<Path> newTop10 = new ArrayList<>();
        int l = 0, r = 0;
        while (l < res1.top10.size() && r < res2.top10.size() && newTop10.size() < 10) {
            var path1 = res1.top10.get(l);
            var path2 = res2.top10.get(r);
            if (path1.compareTo(path2) < 0) {
                newTop10.add(path1);
                l++;
            } else {
                newTop10.add(path2);
                r++;
            }
        }
        while (l < res1.top10.size() && newTop10.size() < 10) {
            newTop10.add(res1.top10.get(l));
            l++;
        }
        while (r < res2.top10.size() && newTop10.size() < 10) {
            newTop10.add(res2.top10.get(r));
            r++;
        }
        return new QueryResult(res1.total + res2.total, newTop10);
    }
}
