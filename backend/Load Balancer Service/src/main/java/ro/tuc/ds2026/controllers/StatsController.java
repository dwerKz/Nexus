package ro.tuc.ds2026.controllers;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.tuc.ds2026.messaging.MeasurementDistributor;
import ro.tuc.ds2026.messaging.MeasurementDistributor.Stats;

@RestController
@RequestMapping("/lb")
public class StatsController {
    private final MeasurementDistributor distributor;

    public StatsController(MeasurementDistributor distributor) {
        this.distributor = distributor;
    }

    @GetMapping("/stats")
    public Stats stats() {
        return distributor.stats();
    }
}
