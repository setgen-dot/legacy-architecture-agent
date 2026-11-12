package demo.service;

import demo.repository.OrderRepository;

public class OrderService {
    private final OrderRepository repository;

    public OrderService(OrderRepository repository) {
        this.repository = repository;
    }

    public String describe(long id) {
        return repository.findById(id);
    }
}
