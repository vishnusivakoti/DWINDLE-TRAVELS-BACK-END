package com.Project.Security.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.Project.Security.entity.UserInfo;

import java.util.List;
import java.util.Optional;

public interface UserInfoRepository extends JpaRepository<UserInfo, Integer> {
    Optional<UserInfo> findByName(String username);
   @Query("SELECT u FROM UserInfo u WHERE u.roles = 'ROLE_ADMIN' OR u.roles = 'ROLE_HR'")
   List<UserInfo> getAll();
}
