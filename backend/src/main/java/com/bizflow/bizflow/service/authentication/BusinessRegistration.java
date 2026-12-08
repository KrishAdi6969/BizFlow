package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Creates the business and staff membership for a newly saved user in the caller's transaction. */
@Component
@RequiredArgsConstructor
public class BusinessRegistration {
    private final BusinessRepository businesses;
    private final StaffRepository staffMembers;

    void createMembership(Long userId, String firstName, String lastName) {
        Business business = businesses.save(Business.forRegistration(System.currentTimeMillis()));
        Staff staff = Staff.builder()
                .firstName(firstName)
                .lastName(lastName)
                .userId(userId)
                .build();
        staff.setBusinessId(business.getId());
        staffMembers.save(staff);
    }
}
