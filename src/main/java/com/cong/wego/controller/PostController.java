package com.cong.wego.controller;


import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cong.wego.common.BaseResponse;
import com.cong.wego.common.ErrorCode;
import com.cong.wego.common.ResultUtils;
import com.cong.wego.constant.CommonConstant;
import com.cong.wego.exception.BusinessException;
import com.cong.wego.model.dto.post.PostAddRequest;
import com.cong.wego.model.dto.post.PostDoThumbRequest;
import com.cong.wego.model.dto.post.PostQueryRequest;
import com.cong.wego.model.entity.Post;
import com.cong.wego.model.entity.PostThumb;

import java.util.function.Function;
import java.util.stream.Collectors;

import com.cong.wego.model.entity.User;
import com.cong.wego.model.vo.post.PostVO;
import com.cong.wego.service.PostService;
import com.cong.wego.service.PostThumbService;
import com.cong.wego.service.UserService;
import com.github.benmanes.caffeine.cache.CacheLoader;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;


/**
 * 帖子接口
 *
 * @author yang
 */
@RestController
@RequestMapping("/post")
@Slf4j
public class PostController {

    @Resource
    private PostService postService;

    @Resource
    private UserService userService;

    @Resource
    private PostThumbService postThumbService;

    // IO 型线程池
    private final ExecutorService ioExecutorService = new ThreadPoolExecutor(4, 20, 10, TimeUnit.MINUTES,
            new ArrayBlockingQueue<>(10000));

    // 单帖子获取缓存，key 为 postId，value 为 post
    LoadingCache<Long, Post> postGetCache = Caffeine.newBuilder().expireAfterWrite(12, TimeUnit.HOURS)
            .maximumSize(5_000).build(new CacheLoader<Long, Post>() {
                @Override
                public @Nullable Post load(@NonNull Long postId) throws Exception {
                    return postService.getById(postId);
                }
            });


    // region 增删改查

    /**
     * 创建
     *
     * @param postAddRequest
     * @param request
     * @return
     */
    @PostMapping("/add")
    public BaseResponse<Long> addPost(@RequestBody PostAddRequest postAddRequest, HttpServletRequest request) {
        if (postAddRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        Post post = new Post();
        BeanUtils.copyProperties(postAddRequest, post);
        // 校验
        postService.validPost(post, true);
        User loginUser = userService.getLoginUser();
        post.setUserId(loginUser.getId());
        boolean result = postService.save(post);
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR);
        }
        // 移除缓存
        long newPostId = post.getId();
        postGetCache.invalidate(newPostId);
        return ResultUtils.success(newPostId);
    }



    /**
     * 根据 id 获取
     *
     * @param id
     * @return
     */
    @GetMapping("/get")
    public BaseResponse<Post> getPostById(long id) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        Post post = postGetCache.get(id);
        return ResultUtils.success(post);
    }


    /**
     * 分页获取列表
     *
     * @param postQueryRequest
     * @param request
     * @return
     */
    @GetMapping("/list/page")
    public BaseResponse<Page<PostVO>> listPostByPage(PostQueryRequest postQueryRequest, HttpServletRequest request) {
        if (postQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        Post postQuery = new Post();
        BeanUtils.copyProperties(postQueryRequest, postQuery);
        long current = postQueryRequest.getCurrent();
        long size = postQueryRequest.getPageSize();
        String sortField = postQueryRequest.getSortField();
        String sortOrder = postQueryRequest.getSortOrder();
        String content = postQuery.getContent();
        // content 需支持模糊搜索
        postQuery.setContent(null);
        // 限制爬虫
        if (size > 50) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        QueryWrapper<Post> queryWrapper = new QueryWrapper<>(postQuery);
        queryWrapper.like(StringUtils.isNotBlank(content), "content", content);
        queryWrapper.orderBy(StringUtils.isNotBlank(sortField),
                sortOrder.equals(CommonConstant.SORT_ORDER_ASC), sortField);
        Page<Post> postPage = postService.page(new Page<>(current, size), queryWrapper);
        Map<Long, List<PostVO>> postIdListMap = postPage.getRecords().stream().map(new Function<Post, PostVO>() {
            @Override
            public PostVO apply(Post post) {
                PostVO postVO = new PostVO();
                BeanUtils.copyProperties(post, postVO);
                postVO.setHasThumb(false);
                return postVO;
            }
        }).collect(Collectors.groupingBy(new Function<PostVO, Long>() {
            @Override
            public Long apply(PostVO postVO1) {
                return postVO1.getId();
            }
        }));
        // 已登录，获取用户点赞状态
        try {
            User loginUser = userService.getLoginUser();
            QueryWrapper<PostThumb> postThumbQueryWrapper = new QueryWrapper<>();
            postThumbQueryWrapper.in("postId", postIdListMap.keySet());
            postThumbQueryWrapper.eq("userId", loginUser.getId());
            List<PostThumb> postThumbList = postThumbService.list(postThumbQueryWrapper);
            postThumbList.forEach(postThumb ->
                    postIdListMap.get(postThumb.getPostId()).get(0).setHasThumb(true));
        } catch (Exception e) {
            // 用户未登录，不处理
        }
        Page<PostVO> postVOPage = new Page<>(postPage.getCurrent(), postPage.getSize(), postPage.getTotal());
        postVOPage.setRecords(postIdListMap.values().stream()
                .flatMap(Collection::stream)
                .collect(Collectors.toList()));
        return ResultUtils.success(postVOPage);
    }

    // endregion

    /**
     * 点赞 / 取消点赞
     *
     * @param postDoThumbRequest
     * @param request
     * @return resultNum 本次点赞变化数
     */
    @PostMapping("/thumb")
    public BaseResponse<Integer> postDoThumb(@RequestBody PostDoThumbRequest postDoThumbRequest,
                                         HttpServletRequest request) {
        if (postDoThumbRequest == null || postDoThumbRequest.getPostId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 必须登录
        User loginUser = userService.getLoginUser();
        long postId = postDoThumbRequest.getPostId();
        int result = postThumbService.doThumb(postId, loginUser);
        if (result != 0) {
            // 移除缓存
            postGetCache.invalidate(postId);
        }
        return ResultUtils.success(result);
    }

    public static void main(String[] args) throws Exception{
        // 获取相差的天数
        long l = 1000L * 3600L * 24L;
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(new Date("2024-01-18 18:17:08"));
        long timeInMillis1 = calendar.getTimeInMillis();
        System.out.println(timeInMillis1/l);
        calendar.setTime(new Date());
        long timeInMillis2 = calendar.getTimeInMillis();

        System.out.println(timeInMillis2/ l);

        /*long betweenDays =  (timeInMillis2 - timeInMillis1) / (1000L*3600L*24L);
        System.out.println(betweenDays);*/
    }
}
