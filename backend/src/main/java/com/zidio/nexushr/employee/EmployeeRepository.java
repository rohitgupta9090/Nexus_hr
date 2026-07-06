package com.zidio.nexushr.employee;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Employee> findByManagerId(Long managerId);

    List<Employee> findByStatusNot(EmployeeStatus status);

    long countByStatus(EmployeeStatus status);

    long countByDepartmentIdAndStatusNot(Long departmentId, EmployeeStatus status);

    @Query("""
            SELECT e FROM Employee e
            WHERE (:q IS NULL OR LOWER(e.firstName) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(e.lastName) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(e.email) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :q, '%')))
            AND (:departmentId IS NULL OR e.department.id = :departmentId)
            AND (:status IS NULL OR e.status = :status)
            """)
    Page<Employee> search(@Param("q") String q,
                          @Param("departmentId") Long departmentId,
                          @Param("status") EmployeeStatus status,
                          Pageable pageable);
}
