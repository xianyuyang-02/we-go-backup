package com.cong.wego.service;


import com.baomidou.mybatisplus.extension.service.IService;
import com.cong.wego.model.entity.PostThumb;
import com.cong.wego.model.entity.User;

public interface PostThumbService extends IService<PostThumb> {

    /**
     * 点赞 / 取消点赞
     *
     * @param postId
     * @param loginUser
     * @return
     */
    int doThumb(long postId, User loginUser);
}
