package com.villagebank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import java.util.*;
public interface ComplaintRepo extends JpaRepository<Complaint, Long> {
    List<Complaint> findByUserIdOrderByIdDesc(Long userId);
}
