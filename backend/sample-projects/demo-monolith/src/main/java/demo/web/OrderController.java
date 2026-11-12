package demo.web;

import demo.service.OrderService;

// Sample source is analyzed as text; it is never built or executed by the agent.
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    public String getOrder(long id) {
        return service.describe(id);
    }
}
