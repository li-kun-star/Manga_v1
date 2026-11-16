package com.lizi.manga_v1.mapper;

import com.lizi.manga_v1.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserMapper {

    void register(User user);

    @Select("SELECT 1 FROM `user` WHERE email = #{email} LIMIT 1")
    Integer getEmailCount(@Param("email") String email);

    @Select("SELECT COUNT(*) FROM `user` WHERE username = #{username}")
    Integer getUsernameCount(@Param("username") String username);

    @Select("SELECT COUNT(*) FROM `user` WHERE email = #{email} AND id <> #{id}")
    Integer countEmailExcludingId(@Param("email") String email, @Param("id") Long id);

    @Select("SELECT * FROM `user` WHERE username = #{username} LIMIT 1")
    User getByUsername(@Param("username") String username);

    @Update("UPDATE `user` SET avatar = #{address}, update_time = NOW() WHERE id = #{userID}")
    void uploadAvatar(@Param("address") String address, @Param("userID") Long userID);

    @Update("UPDATE `user` SET password = #{password}, update_time = #{updateTime} WHERE id = #{id}")
    void updatePassword(@Param("id") Long id,
                        @Param("password") String password,
                        @Param("updateTime") LocalDateTime updateTime);

    User getById(Long id);

    List<User> listUsers(@Param("keyword") String keyword,
                         @Param("offset") int offset,
                         @Param("pageSize") int pageSize);

    Long countUsers(@Param("keyword") String keyword);

    void updateUser(User user);

    void deleteById(Long id);
}
