package com.Chakradhar.YesAuction.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.Chakradhar.YesAuction.dto.ChangePasswordRequest;
import com.Chakradhar.YesAuction.dto.MyAuctionsResponse;
import com.Chakradhar.YesAuction.dto.MyBidsResponse;
import com.Chakradhar.YesAuction.dto.MyProfileResponse;
import com.Chakradhar.YesAuction.dto.SellerStatsResponse;
import com.Chakradhar.YesAuction.dto.UpdateProfileRequest;
import com.Chakradhar.YesAuction.dto.UpdateProfileResponse;
import com.Chakradhar.YesAuction.dto.UserProfileResponse;
import com.Chakradhar.YesAuction.dto.WonAuctionResponse;
import com.Chakradhar.YesAuction.dto.AdminUserResponse;
import com.Chakradhar.YesAuction.entity.Auction;
import com.Chakradhar.YesAuction.entity.AuctionStatus;
import com.Chakradhar.YesAuction.entity.Bid;
import com.Chakradhar.YesAuction.entity.User;
import com.Chakradhar.YesAuction.exception.*;
import com.Chakradhar.YesAuction.repository.AuctionRepository;
import com.Chakradhar.YesAuction.repository.BidRepository;
import com.Chakradhar.YesAuction.repository.UserRepository;

@Service
public class ProfileService {

	private final UserRepository userRepository;
	private final AuctionRepository auctionRepository;
	private final BidRepository bidRepository;
	private final PasswordEncoder passwordEncoder;
	
	public ProfileService(UserRepository userRepository, 
							AuctionRepository auctionRepository,
							BidRepository bidsRepository,
							PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.auctionRepository = auctionRepository;
		this.bidRepository = bidsRepository;
		this.passwordEncoder = passwordEncoder;
	}
	
	public MyProfileResponse getMyProfile(User currentUser) {
		return new MyProfileResponse (
					currentUser.getId(),
					currentUser.getUsername(),
					currentUser.getEmail(),
					currentUser.getMobileNumber(),
					currentUser.getRoles(),
					null, //add createdAt later 
					0, //total auctionsCreated
					0,//totalBidsPlaced
					currentUser.isMobileNumberVerified()
				);
	}
	
	public UserProfileResponse getPublicProfile(String username) {
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new RuntimeException("User not found"));
				
		return new UserProfileResponse(
					user.getId(),
					user.getUsername(),
					user.getRoles().get(0),
					0, 
					0
				);				
	}
	
	public List<AdminUserResponse> getAllUsersForAdmin() {
	    return userRepository.findAll().stream()
	            .map(user -> new AdminUserResponse(
	                    user.getId(),
	                    user.getUsername(),
	                    user.getEmail(),
	                    user.getRoles(),
	                    user.isDeleted(),
	                    user.getDeletedAt() != null ? user.getDeletedAt().toString() : null
	            ))
	            .collect(Collectors.toList());
	}
	
	public Page<MyAuctionsResponse> getMyAuctions(User currentUser, Pageable pageable){
		Page<Auction> auctions = auctionRepository.findBySellerId(currentUser.getId(), pageable);
		
		return auctions.map(a -> {
		    String status;

		    if (a.getEndTime().isBefore(LocalDateTime.now())) {
		        status = "ENDED";
		    } else {
		        status = "ACTIVE";
		    }

		    boolean hasBids = bidRepository.existsByAuctionId(a.getId());

		    return new MyAuctionsResponse(
		        a.getId(),
		        a.getItem().getTitle(),
		        a.getItem().getDescription(),
		        a.getCurrentPrice(),
		        a.getItem().getImageUrl(),
		        a.getEndTime(),
		        status,
		        hasBids
		    );
		});
	}

	// Dashboard summary stats — computed across ALL of the seller's auctions,
	// not just the current page, since totals need the full picture.
	public SellerStatsResponse getSellerStats(User currentUser) {
		long totalAuctions = auctionRepository.countBySellerId(currentUser.getId());
		long activeBids = bidRepository.countActiveBidsForSeller(currentUser.getId());
		var totalEarnings = auctionRepository.sumEarningsBySellerId(currentUser.getId());

		return new SellerStatsResponse(totalAuctions, activeBids, totalEarnings);
	}
	
	public Page<MyBidsResponse> getMyBids(User currentUser, Pageable pageable) {
	    Page<Bid> bids = bidRepository.findByBidderId(currentUser.getId(), pageable);

	    return bids.map(b -> new MyBidsResponse(
	            b.getId(),
	            b.getAuction().getId(),
	            b.getAuction().getItem().getTitle(),
	            b.getAmount(),
	            b.getBidTime(),
	            b.getAuction().getCurrentPrice()
	    ));
	}
	
	// getWonAuctionsCount
	public long getWonAuctionsCount(User currentUser) {
	    List<Bid> userBids = bidRepository.findByBidderId(currentUser.getId());

	    return userBids.stream()
	            .filter(bid -> bid.getAuction().getStatus() == AuctionStatus.ENDED)
	            .filter(bid -> {
	                Bid highest = bidRepository
	                        .findTopByAuctionIdOrderByAmountDesc(bid.getAuction().getId())
	                        .orElse(null);
	                return highest != null && highest.getId().equals(bid.getId());
	            })
	            .count();
	}
	
	
	@Transactional
	public UpdateProfileResponse updateProfile(User currentUser, UpdateProfileRequest request) {

	    // Check if email is already taken by another user
	    if (!currentUser.getEmail().equalsIgnoreCase(request.getEmail())) {
	        if (userRepository.existsByEmail(request.getEmail())) {
	            throw new RuntimeException("Email is already in use by another user");
	        }
	    }

	    // Check if username is already taken by another user
	    if (!currentUser.getUsername().equals(request.getUsername())) {
	        if (userRepository.existsByUsername(request.getUsername())) {
	            throw new RuntimeException("Username is already taken");
	        }
	    }
	    
	    if(!currentUser.getMobileNumber().equals(request.getMobileNumber())) {
	    	if(userRepository.existsByMobileNumber(request.getMobileNumber())) {
	    		throw new RuntimeException("Same mobile number can't be used for two accounts.");
	    	}
	    }

	    currentUser.setUsername(request.getUsername());
	    currentUser.setEmail(request.getEmail());
	    currentUser.setMobileNumber(request.getMobileNumber());

	    userRepository.save(currentUser);

	    return new UpdateProfileResponse(
	            currentUser.getUsername(),
	            currentUser.getEmail(),
	            currentUser.getMobileNumber(),
	            "Profile updated successfully"
	    );
	}
	
	
	@Transactional
	public String changePassword(User currentUser, ChangePasswordRequest request) {

	    // Verify current password
	    if (!passwordEncoder.matches(request.getCurrentPassword(), currentUser.getPassword())) {
	        throw new RuntimeException("Current password is incorrect");
	    }

	    // Update with new password (hashed)
	    currentUser.setPassword(passwordEncoder.encode(request.getNewPassword()));
	    userRepository.save(currentUser);

	    return "Password changed successfully";
	}
	
    @Transactional
    public void deleteAccount(User currentUser) {
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.isDeleted()) {
            throw new RuntimeException("Account already deleted");
        }

        // 1. Anonymize personal data
        user.setOriginalUsername(user.getUsername()); // optional backup
        user.setUsername("deleted_user_" + user.getId());
        user.setEmail("deleted_" + user.getId() + "@yesauction.deleted");
        user.setPassword(passwordEncoder.encode(java.util.UUID.randomUUID().toString())); // invalidate password
        user.setDeleted(true);
        user.setDeletedAt(LocalDateTime.now());

        userRepository.save(user);

       }
    
    @Transactional
    public void softDeleteUserByAdmin(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.isDeleted()) {
            throw new RuntimeException("User is already deleted");
        }

        // Prevent deleting other admins (optional but recommended)
        if (user.getRoles().contains("ROLE_ADMIN")) {
            throw new RuntimeException("Cannot delete an admin user");
        }

        user.setOriginalUsername(user.getUsername());
        user.setUsername("deleted_user_" + user.getId());
        user.setEmail("deleted_" + user.getId() + "@yesauction.deleted");
        user.setPassword(passwordEncoder.encode(java.util.UUID.randomUUID().toString()));
        user.setDeleted(true);
        user.setDeletedAt(LocalDateTime.now());

        userRepository.save(user);
    }
    
    
    public List<WonAuctionResponse> getWonAuctions(User user) {
        List<Bid> wonBids = bidRepository.findWonBidsByUserId(user.getId());

        return wonBids.stream()
                .map(bid -> {
                    Auction auction = bid.getAuction();
                    return new WonAuctionResponse(
                            auction.getId(),
                            auction.getItem().getTitle(),
                            auction.getItem().getImageUrl(),
                            bid.getAmount(),
                            auction.getEndTime(),
                            auction.getSeller().getUsername()
                    );
                })
                .collect(Collectors.toList());
    }
}