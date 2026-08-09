package com.example.apidoc.dto;

import lombok.Data;

@Data
public class Result<T> {

	/**
	 * 响应状态码
	 */
	int code;

	/**
	 * message
	 */
	String message;

	/**
	 * 数据
	 */
	T data;
}
