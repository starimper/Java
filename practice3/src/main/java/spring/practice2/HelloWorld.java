package spring.practice2;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import spring.practice2.service.CityTimeService;
import spring.practice2.service.DebugTimeService;
import spring.practice2.service.TimeService;

@RestController
public class HelloWorld {

    private final TimeService timeService;
    private final ObjectProvider<DebugTimeService> debugTimeService;
    private final CityTimeService cityTimeService;

    public HelloWorld(TimeService timeService,
                       ObjectProvider<DebugTimeService> debugTimeService,
                       CityTimeService cityTimeService) {
        this.timeService = timeService;
        this.debugTimeService = debugTimeService;
        this.cityTimeService = cityTimeService;
    }

    @GetMapping("/get/time")
    public String time() {
        return timeService.describe();
    }

    @GetMapping("/get/time/debug")
    public String debugTime() {
        DebugTimeService debug = debugTimeService.getIfAvailable();
        return debug != null
                ? debug.describe()
                : "Debug time service is not active on this profile (app.debug=false).";
    }

    @GetMapping("/get/time/city")
    public String cityTime() {
        return cityTimeService.describe();
    }

}
